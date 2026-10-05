package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImOfflineQueueService;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 20260902-新增：Redis List 版离线队列实现。
 * <p>
 * 用 RPUSH 入队、循环 LPOP 出队，配合 EXPIRE 做 TTL。选 List 而不是 ZSet/Sorted Set
 * 是因为离线补发只要求「按产生顺序取走再删」（FIFO：RPUSH + LPOP），List 语义最直接。
 * <p>
 * 队列元素存 {@code Map<String,String>} 而非 DTO：Redis 序列化器是
 * {@code GenericJackson2JsonRedisSerializer} 且开了 default typing，直接塞 DTO 会在
 * 字段增减（尤其 LocalDateTime）时反序列化失败，用扁平字符串 Map 最稳。
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImOfflineQueueServiceImpl implements ImOfflineQueueService {

    private static final String QUEUE_PREFIX = "im:offline:q:";
    private static final String LOCK_PREFIX = "im:offline:lock:";
    private static final long LOCK_TTL_SECONDS = 10L;

    private final RedisTemplate<String, Object> imRedisTemplate;

    @Override
    public void enqueue(String userId, Map<String, String> envelope, long ttlSeconds) {
        if (userId == null || userId.isBlank() || envelope == null || envelope.isEmpty()) return;
        String key = QUEUE_PREFIX + userId;
        try {
            imRedisTemplate.opsForList().rightPush(key, envelope);
            imRedisTemplate.expire(key, Math.max(ttlSeconds, 60L), TimeUnit.SECONDS);
            log.debug("[IM-OfflineQ] 入队成功: userId={}, msgId={}", userId, envelope.get("msgId"));
        } catch (Exception e) {
            // 队列写失败不能影响主流程：内存队列仍在，最坏情况是靠历史记录兜底
            log.error("[IM-OfflineQ] 入队失败: userId={}, msgId={}, err={}",
                    userId, envelope.get("msgId"), e.getMessage());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> drain(String userId) {
        if (userId == null || userId.isBlank()) return Collections.emptyList();
        String key = QUEUE_PREFIX + userId;
        List<Map<String, String>> result = new ArrayList<>();
        try {
            // 20260911-修复：LPOP 保证 FIFO（与 RPUSH 配对）；批量上限防止一次打满内存
            final int maxBatch = 500;
            Object item;
            int n = 0;
            while (n < maxBatch && (item = imRedisTemplate.opsForList().leftPop(key)) != null) {
                n++;
                if (item instanceof Map<?, ?> raw) {
                    Map<String, String> normalized = new LinkedHashMap<>();
                    raw.forEach((k, v) -> normalized.put(String.valueOf(k), v == null ? "" : String.valueOf(v)));
                    result.add(normalized);
                }
            }
            if (!result.isEmpty()) {
                log.info("[IM-OfflineQ] 取出离线消息: userId={}, count={}", userId, result.size());
            }
        } catch (Exception e) {
            log.error("[IM-OfflineQ] 取出离线消息失败: userId={}, err={}", userId, e.getMessage());
        }
        return result;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> peek(String userId) {
        if (userId == null || userId.isBlank()) return Collections.emptyList();
        String key = QUEUE_PREFIX + userId;
        List<Map<String, String>> result = new ArrayList<>();
        try {
            // G1-5 修复：LRANGE 只读快照不删除，配合「推送成功后才 remove」实现至少一次投递
            final int maxBatch = 500;
            List<Object> items = imRedisTemplate.opsForList().range(key, 0, maxBatch - 1L);
            if (items == null || items.isEmpty()) {
                return result;
            }
            for (Object item : items) {
                if (item instanceof Map<?, ?> raw) {
                    Map<String, String> normalized = new LinkedHashMap<>();
                    raw.forEach((k, v) -> normalized.put(String.valueOf(k), v == null ? "" : String.valueOf(v)));
                    result.add(normalized);
                }
            }
            if (!result.isEmpty()) {
                log.debug("[IM-OfflineQ] 读取离线消息快照: userId={}, count={}", userId, result.size());
            }
        } catch (Exception e) {
            log.error("[IM-OfflineQ] 读取离线消息快照失败: userId={}, err={}", userId, e.getMessage());
        }
        return result;
    }

    @Override
    public void remove(String userId, String msgId) {
        if (userId == null || msgId == null) return;
        removeBatch(userId, List.of(msgId));
    }

    @Override
    public void removeBatch(String userId, Collection<String> msgIds) {
        if (userId == null) return;
        // 空集合直接返回：逐条版传单个 msgId 时集合恒非空，这里只是多一道防御
        Set<String> targets = msgIds == null ? Set.of()
                : msgIds.stream().filter(id -> id != null && !id.isBlank()).collect(Collectors.toSet());
        if (targets.isEmpty()) return;
        // 加锁：避免与并发的 drain / 另一批删除交错。锁 TTL 只有几秒，短退避后重试一次。
        String lockKey = LOCK_PREFIX + userId;
        String lockToken = UUID.randomUUID().toString();
        Boolean locked = Boolean.FALSE;
        try {
            locked = imRedisTemplate.opsForValue().setIfAbsent(lockKey, lockToken, LOCK_TTL_SECONDS, TimeUnit.SECONDS);
            if (!Boolean.TRUE.equals(locked)) {
                // 逐条版锁被占时只跳过这一条，下一条消息的删除仍会执行；
                // 批量版若同样直接放弃，放大效应就是整批都删不掉 ——
                // Stream 补发路径里消息已从 Stream 删除，残留在这里会导致下次上线重复推送。
                log.warn("[IM-OfflineQ] 删除时锁被占用，短退避后重试: userId={}, count={}", userId, targets.size());
                if (!acquireAfterBackoff(imRedisTemplate, lockKey, lockToken)) {
                    log.warn("[IM-OfflineQ] 重试仍未获得锁，本批删除放弃（消息将保留并在下次补发时重试）: userId={}, count={}",
                            userId, targets.size());
                    return;
                }
                locked = Boolean.TRUE;
            }
            String key = QUEUE_PREFIX + userId;
            // 逐条 LREM 删除，不做 delete + 重建。
            // 重建方案（DEL 后把剩余元素逐条 RPUSH 回去）中间存在「已删未建」的窗口，
            // 此刻崩溃或 Redis 故障就会整条队列丢失；LREM 是单命令原子操作，不存在该窗口。
            // 副作用是 TTL 不再被重置 —— 反而更对，重建方案每次删除都会把队列续命 7 天。
            byte[][] doomed = selectDoomed(key, targets);
            if (doomed.length == 0) {
                return;
            }
            imRedisTemplate.execute((RedisCallback<Long>) connection -> {
                byte[] rawKey = rawKey(key);
                long removed = 0L;
                for (byte[] element : doomed) {
                    Long one = connection.listCommands().lRem(rawKey, 1L, element);
                    removed += one == null ? 0L : one;
                }
                return removed;
            });
            log.debug("[IM-OfflineQ] 批量删除离线消息: userId={}, targets={}, removed={}",
                    userId, targets.size(), doomed.length);
        } catch (Exception e) {
            log.warn("[IM-OfflineQ] 删除离线消息失败: userId={}, count={}, err={}",
                    userId, targets.size(), e.getMessage());
        } finally {
            if (Boolean.TRUE.equals(locked)) {
                try {
                    Object current = imRedisTemplate.opsForValue().get(lockKey);
                    if (lockToken.equals(String.valueOf(current))) {
                        imRedisTemplate.delete(lockKey);
                    }
                } catch (Exception ignored) {
                    // lock TTL 会兜底释放
                }
            }
        }
    }

    /**
     * 从队列快照里挑出「应当被删掉的元素原始字节」。
     *
     * <p>返回的是序列化后的原始字节而不是解出来的对象，因为 LREM 按字节比对，
     * 只有原样回填才能精确命中同一条消息。
     *
     * <p>逐条版对同一 msgId 只删首条匹配，这里用 consumed 复刻该行为：
     * 队列里若存在重复 msgId，批量删除不能比逐条删除删得更多。
     * LREM count=1 本身也是「只删首条」，两者语义一致。
     */
    private byte[][] selectDoomed(String key, Set<String> targets) {
        List<byte[]> raw = imRedisTemplate.execute((RedisCallback<List<byte[]>>) connection ->
                connection.listCommands().lRange(rawKey(key), 0, -1));
        if (raw == null || raw.isEmpty()) {
            return new byte[0][];
        }
        RedisSerializer<?> serializer = imRedisTemplate.getValueSerializer();
        List<byte[]> doomed = new ArrayList<>(Math.min(raw.size(), targets.size()));
        Set<String> consumed = new HashSet<>();
        for (byte[] element : raw) {
            String msgId = readMsgId(serializer, element);
            if (msgId != null && targets.contains(msgId) && consumed.add(msgId)) {
                doomed.add(element);
            }
        }
        return doomed.toArray(new byte[0][]);
    }

    /** 取出队列元素的 msgId；不是 Map 或反序列化失败时返回 null（该元素不参与删除）。 */
    private String readMsgId(RedisSerializer<?> serializer, byte[] element) {
        try {
            Object value = serializer.deserialize(element);
            if (value instanceof Map<?, ?> map) {
                Object msgId = map.get("msgId");
                return msgId == null ? null : String.valueOf(msgId);
            }
        } catch (Exception e) {
            // 单个元素读不出来不影响其余元素的删除判定
            log.debug("[IM-OfflineQ] 队列元素反序列化失败，跳过该元素: err={}", e.getMessage());
        }
        return null;
    }

    /** 队列 key 的原始字节。LREM / LRANGE 走的是底层命令，绕过了 template 的 key 序列化。 */
    @SuppressWarnings("unchecked")
    private byte[] rawKey(String key) {
        // key 序列化器在配置里固定是 StringRedisSerializer，这里取回后按 String 用
        RedisSerializer<String> keySerializer = (RedisSerializer<String>) imRedisTemplate.getKeySerializer();
        return keySerializer.serialize(key);
    }

    /**
     * 短退避后重试一次加锁。
     * <p>
     * 退避量刻意取小于锁 TTL 的随机值：既给持锁方（drain / 逐条删除）让出执行窗口，
     * 又不会等到锁自然过期才动手。加锁失败只说明此刻有人在改同一个用户的队列，
     * 不是错误，所以不抛异常，由调用方决定放弃还是继续。
     * </p>
     */
    private boolean acquireAfterBackoff(RedisTemplate<String, Object> template, String lockKey, String lockToken) {
        long backoffMs = 30L + (long) (Math.random() * 90);
        try {
            Thread.sleep(backoffMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        try {
            return Boolean.TRUE.equals(template.opsForValue()
                    .setIfAbsent(lockKey, lockToken, LOCK_TTL_SECONDS, TimeUnit.SECONDS));
        } catch (Exception e) {
            log.warn("[IM-OfflineQ] 重试加锁异常: lockKey={}, err={}", lockKey, e.getMessage());
            return false;
        }
    }

    @Override
    public long size(String userId) {
        if (userId == null || userId.isBlank()) return 0L;
        try {
            Long size = imRedisTemplate.opsForList().size(QUEUE_PREFIX + userId);
            return size == null ? 0L : size;
        } catch (Exception e) {
            return 0L;
        }
    }
}
