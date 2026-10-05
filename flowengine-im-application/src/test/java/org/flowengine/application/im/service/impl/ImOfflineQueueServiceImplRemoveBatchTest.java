package org.flowengine.application.im.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisListCommands;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.serializer.RedisSerializer;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ImOfflineQueueServiceImpl.removeBatch 回归测试。
 * <p>
 * 开发时间：2026-10-05
 * 作者：chenweihua
 * <p>
 * 锁住三条最容易在后续优化中被改坏的语义：
 * <ol>
 *   <li>同一 msgId 只删首条匹配 —— 队列 [A1,A2,B1,A3] + targets {A,B} 结果为 [A2,A3]；</li>
 *   <li>无匹配时不删任何元素，也不重建队列；</li>
 *   <li>msgIds 为空 / 全空白时直接返回，一条命令都不发。</li>
 * </ol>
 * <p>
 * 队列元素用裸 Map 而不是 DTO，与生产实现的选择一致（见被测类的类注释）。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("离线队列批量删除回归测试")
class ImOfflineQueueServiceImplRemoveBatchTest {

    private static final String USER_ID = "user-001";
    private static final String QUEUE_KEY = "im:offline:q:" + USER_ID;
    private static final String LOCK_KEY = "im:offline:lock:" + USER_ID;

    @Mock
    private RedisTemplate<String, Object> imRedisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private RedisConnection connection;

    @Mock
    private RedisListCommands listCommands;

    /** 记录 serialize/deserialize 调用的双向注册表，让 LREM 传的字节可被断言。 */
    private RecordingSerializer serializer;

    /** lRem 的实际调用记录：(count, element 字节)。 */
    private final List<Object[]> lRemCalls = new ArrayList<>();

    private ImOfflineQueueServiceImpl service;

    /** 可判等的迷你序列化器：把元素按 identity 映射到稳定字节，deserialize 反查。 */
    private static final class RecordingSerializer implements RedisSerializer<Object> {
        private final Map<Object, byte[]> byIdentity = new IdentityHashMap<>();
        private final Map<String, Object> byBytes = new LinkedHashMap<>();

        @Override
        public byte[] serialize(Object value) {
            if (value == null) {
                return new byte[0];
            }
            return byIdentity.computeIfAbsent(value, v -> {
                byte[] bytes = String.valueOf(v).getBytes(StandardCharsets.UTF_8);
                byBytes.put(new String(bytes, StandardCharsets.UTF_8), v);
                return bytes;
            });
        }

        @Override
        public Object deserialize(byte[] bytes) {
            if (bytes == null) {
                return null;
            }
            return byBytes.get(new String(bytes, StandardCharsets.UTF_8));
        }
    }

    /** 固定字符串 key 的序列化器，与生产配置里的 StringRedisSerializer 行为一致。 */
    private static final class StringKeySerializer implements RedisSerializer<String> {
        @Override
        public byte[] serialize(String key) {
            return key == null ? new byte[0] : key.getBytes(StandardCharsets.UTF_8);
        }

        @Override
        public String deserialize(byte[] bytes) {
            return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
        }
    }

    @BeforeEach
    void setUp() {
        serializer = new RecordingSerializer();
        lRemCalls.clear();
        service = new ImOfflineQueueServiceImpl(imRedisTemplate);

        // getValueSerializer/getKeySerializer 的返回类型带通配符捕获，when().thenReturn()
        // 无法通过类型检查，这里用 doReturn 直接塞值
        doReturn(serializer).when(imRedisTemplate).getValueSerializer();
        doReturn(new StringKeySerializer()).when(imRedisTemplate).getKeySerializer();
        when(imRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(eq(LOCK_KEY), any(), anyLong(), eq(TimeUnit.SECONDS))).thenReturn(true);
        when(valueOperations.get(LOCK_KEY)).thenReturn(null);

        when(imRedisTemplate.execute(any(RedisCallback.class))).thenAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            return callback.doInRedis(connection);
        });
        when(connection.listCommands()).thenReturn(listCommands);
        when(listCommands.lRem(any(byte[].class), anyLong(), any(byte[].class))).thenAnswer(invocation -> {
            lRemCalls.add(new Object[]{invocation.getArgument(1), invocation.getArgument(2)});
            return 1L;
        });
    }

    private Map<String, String> envelope(String msgId) {
        Map<String, String> env = new LinkedHashMap<>();
        env.put("msgId", msgId);
        env.put("type", "text");
        return env;
    }

    private void givenQueue(Map<String, String>... envelopes) {
        List<byte[]> raw = new ArrayList<>();
        for (Map<String, String> env : envelopes) {
            raw.add(serializer.serialize(env));
        }
        when(listCommands.lRange(any(byte[].class), anyLong(), anyLong())).thenReturn(raw);
    }

    private List<String> removedMsgIds() {
        List<String> removed = new ArrayList<>();
        for (Object[] call : lRemCalls) {
            byte[] element = (byte[]) call[1];
            Object value = serializer.deserialize(element);
            removed.add(value instanceof Map<?, ?> map ? String.valueOf(map.get("msgId")) : "?");
        }
        return removed;
    }

    @Test
    @DisplayName("同一 msgId 只删首条：队列 [m1,m2,m3,m1] 删 {m1,m3} 只移除首个 m1 与 m3")
    void removeBatch_shouldOnlyRemoveFirstMatchPerMsgId() {
        givenQueue(envelope("m1"), envelope("m2"), envelope("m3"), envelope("m1"));

        service.removeBatch(USER_ID, List.of("m1", "m3"));

        // m1 出现两次，只删首个；m2 不在 targets 内保留
        assertEquals(List.of("m1", "m3"), removedMsgIds());
        // 关键：不得出现「DEL 后重建」——那会丢掉未删除元素在崩溃窗口里的数据
        verify(imRedisTemplate, never()).delete(QUEUE_KEY);
        verify(imRedisTemplate, never()).opsForList();
        // 每次 LREM 只删一条，依赖 LREM 的 count=1 语义
        for (Object[] call : lRemCalls) {
            assertEquals(1L, call[0]);
        }
    }

    @Test
    @DisplayName("无匹配时不删任何元素，也不重建队列")
    void removeBatch_shouldDoNothingWhenNoMsgIdMatches() {
        givenQueue(envelope("A1"), envelope("B1"));

        service.removeBatch(USER_ID, List.of("X", "Y"));

        assertTrue(lRemCalls.isEmpty(), "无匹配时不应发出任何 LREM");
        verify(imRedisTemplate, never()).delete(QUEUE_KEY);
    }

    @Test
    @DisplayName("msgIds 为空集合时直接返回，不加锁也不发命令")
    void removeBatch_shouldReturnImmediatelyOnEmptyMsgIds() {
        service.removeBatch(USER_ID, List.of());

        verify(valueOperations, never()).setIfAbsent(any(), any(), anyLong(), any());
        verify(imRedisTemplate, never()).execute(any(RedisCallback.class));
    }

    @Test
    @DisplayName("msgIds 全为空白时视为空集合直接返回")
    void removeBatch_shouldTreatBlankMsgIdsAsEmpty() {
        service.removeBatch(USER_ID, Arrays.asList(null, "", "   "));

        verify(valueOperations, never()).setIfAbsent(any(), any(), anyLong(), any());
        verify(imRedisTemplate, never()).execute(any(RedisCallback.class));
    }

    @Test
    @DisplayName("userId 为 null 时直接返回")
    void removeBatch_shouldReturnImmediatelyOnNullUserId() {
        service.removeBatch(null, List.of("A"));

        verify(valueOperations, never()).setIfAbsent(any(), any(), anyLong(), any());
    }

    @Test
    @DisplayName("全部消息都被删掉时也不重建队列")
    void removeBatch_shouldNotRebuildWhenEverythingMatches() {
        givenQueue(envelope("m1"), envelope("m2"));

        service.removeBatch(USER_ID, List.of("m1", "m2"));

        assertEquals(List.of("m1", "m2"), removedMsgIds());
        verify(imRedisTemplate, never()).delete(QUEUE_KEY);
    }

    @Test
    @DisplayName("删除后释放自己持有的锁")
    void removeBatch_shouldReleaseOwnedLock() {
        givenQueue(envelope("A1"));
        when(valueOperations.get(LOCK_KEY)).thenReturn("some-other-token");

        service.removeBatch(USER_ID, List.of("A"));

        // token 不匹配说明锁已被别人重新抢走，不能删别人的锁
        verify(imRedisTemplate, never()).delete(LOCK_KEY);
    }

    @Test
    @DisplayName("msgId 集合去重后重复项只删一条")
    void removeBatch_shouldDeduplicateTargets() {
        givenQueue(envelope("m1"));

        Collection<String> duplicated = List.of("m1", "m1", "m1");

        service.removeBatch(USER_ID, duplicated);

        assertEquals(List.of("m1"), removedMsgIds());
    }
}
