package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImReadRecordService;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 20260902-新增：已读记录服务实现（Redis 版）。
 * <p>
 * 存储结构：
 * <ul>
 *   <li>{@code im:read:users:{msgId}} —— Set，存已读用户 ID，保证同一人重复标记不重复计数</li>
 *   <li>{@code im:read:detail:{msgId}:{userId}} —— String，存 {@code userName|avatar|readTime} 快照</li>
 * </ul>
 * 用一段带分隔符的字符串而不是 Hash 存明细，是因为明细只在这一个地方读写，
 * 单 key 一次 GET 比 Hash 的 hgetall 更省一次网络往返，且天然避免了 Hash 序列化器的类型问题。
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImReadRecordServiceImpl implements ImReadRecordService {

    private static final String USERS_PREFIX = "im:read:users:";
    private static final String DETAIL_PREFIX = "im:read:detail:";

    /**
     * 单次 MGET 的 key 数量上限。消息条数虽在上游截断，但每条的已读人数量不受控，
     * 展开后仍可能上万；MGET 是单线程命令，一次太多会阻塞整个 Redis。
     */
    private static final int MGET_CHUNK_SIZE = 500;
    /** 明细字段分隔符：用户名里不会出现，安全 */
    private static final String DETAIL_SEP = "\u0001";

    private final RedisTemplate<String, Object> imRedisTemplate;

    @Override
    public void recordRead(String msgId, String userId, String userName, String avatar) {
        if (msgId == null || msgId.isBlank() || userId == null || userId.isBlank()) return;
        try {
            String usersKey = USERS_PREFIX + msgId;
            imRedisTemplate.opsForSet().add(usersKey, userId);
            imRedisTemplate.expire(usersKey, READ_RECORD_TTL_SECONDS, TimeUnit.SECONDS);

            String detailKey = DETAIL_PREFIX + msgId + ":" + userId;
            String detail = (userName == null ? "" : userName)
                    + DETAIL_SEP + (avatar == null ? "" : avatar)
                    + DETAIL_SEP + System.currentTimeMillis();
            imRedisTemplate.opsForValue().set(detailKey, detail, READ_RECORD_TTL_SECONDS, TimeUnit.SECONDS);

            log.debug("[IM-ReadRecord] 记录已读: msgId={}, userId={}", msgId, userId);
        } catch (Exception e) {
            // 已读记录属于旁路数据，写失败不能阻断标记已读主流程
            log.error("[IM-ReadRecord] 记录已读失败: msgId={}, userId={}, err={}", msgId, userId, e.getMessage());
        }
    }

    @Override
    public List<Map<String, Object>> listReaders(String msgId) {
        if (msgId == null || msgId.isBlank()) return Collections.emptyList();
        try {
            Set<Object> userIds = imRedisTemplate.opsForSet().members(USERS_PREFIX + msgId);
            if (userIds == null || userIds.isEmpty()) return Collections.emptyList();

            List<String> ordered = new ArrayList<>(userIds.size());
            for (Object raw : userIds) {
                ordered.add(String.valueOf(raw));
            }
            // 明细一次 MGET 取回，缺失的补默认值，与逐条 GET 的结果一致
            Map<String, Object> details = fetchDetails(msgId, ordered);
            return buildReaders(msgId, ordered, details);
        } catch (Exception e) {
            log.error("[IM-ReadRecord] 查询已读人员失败: msgId={}, err={}", msgId, e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public Map<String, List<Map<String, Object>>> listReadersBatch(List<String> msgIds) {
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
        if (msgIds == null || msgIds.isEmpty()) {
            return result;
        }
        List<String> validIds = msgIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .toList();
        if (validIds.isEmpty()) {
            return result;
        }

        // 第一步：一次 pipeline 取回所有消息的已读人集合。
        // 传 valueSerializer 让 Spring 直接把 SMEMBERS 结果反序列化成对象，
        // 不自己处理 byte[]，避免与 GenericJackson2Json 的类型还原规则脱节
        Map<String, Set<Object>> membersByMsgId = new LinkedHashMap<>();
        try {
            List<Object> results = imRedisTemplate.executePipelined(
                    (RedisCallback<Object>) connection -> {
                        for (String msgId : validIds) {
                            // 必须用 keySerializer 编码，不能用 getStringSerializer()：
                            // 两者是 RedisTemplate 里各自独立的字段，只有当前配置下
                            // 恰好都被设成 StringRedisSerializer 才字节一致。
                            // 一旦 keySerializer 换成带前缀/加密的实现，这里就会用错误编码查 key，
                            // 结果是全部 miss 且没有任何日志，已读列表静默变空。
                            connection.setCommands().sMembers(serializeKey(USERS_PREFIX + msgId));
                        }
                        return null;
                    },
                    imRedisTemplate.getValueSerializer());
            for (int i = 0; i < validIds.size(); i++) {
                Object raw = (results != null && i < results.size()) ? results.get(i) : null;
                membersByMsgId.put(validIds.get(i), toMemberSet(raw));
            }
        } catch (Exception e) {
            // 整批失败时逐条回退，保证单条失败不影响其它消息的既有语义
            log.error("[IM-ReadRecord] 批量查询已读人员集合失败，回退逐条: count={}, err={}",
                    validIds.size(), e.getMessage());
            for (String msgId : validIds) {
                membersByMsgId.put(msgId, toMemberSet(
                        imRedisTemplate.opsForSet().members(USERS_PREFIX + msgId)));
            }
        }

        // 第二步：把所有消息的明细 key 拼成一批，一次 MGET
        List<String> allDetailKeys = new ArrayList<>();
        for (String msgId : validIds) {
            for (Object userId : membersByMsgId.getOrDefault(msgId, Collections.emptySet())) {
                allDetailKeys.add(DETAIL_PREFIX + msgId + ":" + userId);
            }
        }
        Map<String, Object> allDetails = fetchDetailKeys(allDetailKeys);

        for (String msgId : validIds) {
            Set<Object> members = membersByMsgId.getOrDefault(msgId, Collections.emptySet());
            if (members.isEmpty()) {
                result.put(msgId, Collections.emptyList());
                continue;
            }
            List<String> ordered = new ArrayList<>(members.size());
            for (Object raw : members) {
                ordered.add(String.valueOf(raw));
            }
            Map<String, Object> details = new HashMap<>(ordered.size());
            for (String userId : ordered) {
                details.put(userId, allDetails.get(DETAIL_PREFIX + msgId + ":" + userId));
            }
            result.put(msgId, buildReaders(msgId, ordered, details));
        }
        return result;
    }

    /** 单条消息的明细读取：一次 MGET，key 为 {@code detail:msgId:userId}。 */
    private Map<String, Object> fetchDetails(String msgId, List<String> userIds) {
        List<String> keys = new ArrayList<>(userIds.size());
        for (String userId : userIds) {
            keys.add(DETAIL_PREFIX + msgId + ":" + userId);
        }
        Map<String, Object> raw = fetchDetailKeys(keys);
        Map<String, Object> byUserId = new HashMap<>(userIds.size());
        for (int i = 0; i < userIds.size(); i++) {
            byUserId.put(userIds.get(i), raw.get(keys.get(i)));
        }
        return byUserId;
    }

    /**
     * 用 keySerializer 编码 Redis key。
     * <p>
     * {@code RedisTemplate} 的 keySerializer 与 stringSerializer 是两个独立字段，
     * 后者只在构造时固定为 UTF-8 且不受配置影响。pipeline 里发命令拿不到 template
     * 的编码逻辑，只能自己编码，必须显式取 keySerializer 才与 {@code opsForXxx}
     * 系列方法发出的 key 编码一致。
     * </p>
     */
    @SuppressWarnings("unchecked")
    private byte[] serializeKey(String key) {
        RedisSerializer<String> serializer = (RedisSerializer<String>) imRedisTemplate.getKeySerializer();
        return serializer == null ? key.getBytes(java.nio.charset.StandardCharsets.UTF_8) : serializer.serialize(key);
    }

    /**
     * 分批 MGET 取回全部明细。
     * <p>
     * 分批是必要的：入参里的消息条数由前端控制，虽然已在上游截断，
     * 但每条消息的已读人数量不受控，展开后的 key 总量仍可能上万；
     * MGET 是单线程命令，一次太多会把 Redis 卡住。
     * </p>
     * <p>
     * 失败不静默降级：明细读不到会让所有已读人的昵称、头像、阅读时间全变空，
     * 前端渲染出一批匿名用户，而真实数据就在 Redis 里。宁可让调用方收到失败
     * 也不能让它把「查不到」当成「没有」。
     * </p>
     */
    private Map<String, Object> fetchDetailKeys(List<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Object> byKey = new HashMap<>(keys.size());
        int total = keys.size();
        for (int from = 0; from < total; from += MGET_CHUNK_SIZE) {
            List<String> chunk = keys.subList(from, Math.min(from + MGET_CHUNK_SIZE, total));
            try {
                List<Object> values = imRedisTemplate.opsForValue().multiGet(chunk);
                for (int i = 0; i < chunk.size(); i++) {
                    byKey.put(chunk.get(i), (values != null && i < values.size()) ? values.get(i) : null);
                }
            } catch (Exception e) {
                log.error("[IM-ReadRecord] 批量读取已读明细失败: 已完成 {}/{} 批, err={}",
                        from / MGET_CHUNK_SIZE + 1, (total + MGET_CHUNK_SIZE - 1) / MGET_CHUNK_SIZE, e.getMessage());
                throw new IllegalStateException("批量读取已读明细失败", e);
            }
        }
        return byKey;
    }

    /**
     * 把 pipeline 的返回值统一成 Set，null 视为空集合。
     * <p>
     * pipeline 传了 valueSerializer 后，SMEMBERS 的返回类型由 Lettuce 命令决定
     * （恒为 Set），Spring 负责逐元素反序列化，所以只有 Set 与 null 两种形态。
     * </p>
     */
    private Set<Object> toMemberSet(Object raw) {
        if (raw instanceof Set<?> set) {
            return new LinkedHashSet<>(set);
        }
        return Collections.emptySet();
    }

    /** 按给定顺序组装已读人列表，字段与前端 ReadRecord 一一对应。 */
    private List<Map<String, Object>> buildReaders(String msgId, List<String> userIds, Map<String, Object> details) {
        List<Map<String, Object>> readers = new ArrayList<>(userIds.size());
        for (String userId : userIds) {
            Map<String, Object> reader = new LinkedHashMap<>();
            // id 用「msgId:userId」合成，保证跨消息拍平后 key 仍然唯一
            reader.put("id", msgId + ":" + userId);
            reader.put("msgId", msgId);
            reader.put("userId", userId);
            parseDetail(details.get(userId), reader);
            readers.add(reader);
        }
        return readers;
    }

    @Override
    public void remove(String msgId) {
        if (msgId == null || msgId.isBlank()) return;
        try {
            // 直接取已读人集合删明细即可：走 listReaders 会额外 MGET 一遍明细快照，
            // 而这里只需要 userId，那批数据读出来就没用了
            Set<Object> userIds = imRedisTemplate.opsForSet().members(USERS_PREFIX + msgId);
            if (userIds != null) {
                for (Object userId : userIds) {
                    imRedisTemplate.delete(DETAIL_PREFIX + msgId + ":" + userId);
                }
            }
            imRedisTemplate.delete(USERS_PREFIX + msgId);
        } catch (Exception e) {
            log.warn("[IM-ReadRecord] 删除已读记录失败: msgId={}, err={}", msgId, e.getMessage());
        }
    }

    /**
     * 拆分明细快照，缺失时补默认值，保证前端拿到结构完整的对象。
     * <p>
     * 入参是已从 Redis 取回的原始值（单条路径自己 GET，批量路径由 MGET 统一取回），
     * 这里只做解析，不再访问 Redis。
     * </p>
     */
    private void parseDetail(Object rawDetail, Map<String, Object> target) {
        String userName = "";
        String avatar = "";
        long readTime = 0L;
        if (rawDetail != null) {
            try {
                String[] parts = String.valueOf(rawDetail).split(DETAIL_SEP, -1);
                if (parts.length > 0) userName = parts[0];
                if (parts.length > 1) avatar = parts[1];
                if (parts.length > 2) {
                    try {
                        readTime = Long.parseLong(parts[2]);
                    } catch (NumberFormatException ignored) {
                        readTime = 0L;
                    }
                }
            } catch (Exception e) {
                log.debug("[IM-ReadRecord] 明细解析异常: err={}", e.getMessage());
            }
        }
        target.put("userName", userName);
        // 字段名对齐前端 ReadRecord.userAvatar（不是 avatar）
        target.put("userAvatar", avatar);
        // readTime 用毫秒数值，前端 new Date(数字) 可直接解析；返回字符串反而会解析成 Invalid Date
        target.put("readTime", readTime);
    }
}
