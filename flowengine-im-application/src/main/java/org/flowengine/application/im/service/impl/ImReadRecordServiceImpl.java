package org.flowengine.application.im.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImReadRecordService;
import org.flowengine.im.infrastructure.mapper.ImMessageReadReceiptMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessageReadReceiptPO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 20260902-新增：已读记录服务实现（Redis 缓存 + 数据库落盘）。
 * <p>
 * 存储结构：
 * <ul>
 *   <li><b>数据库</b> {@code im_message_read_receipt} —— 权威副本，20261020 新增。
 *       表结构见 {@code db/migration/20261020_im_message_read_receipt.sql}。</li>
 *   <li><b>Redis</b> {@code im:read:users:{msgId}} —— Set，存已读用户 ID，保证同一人重复标记不重复计数</li>
 *   <li><b>Redis</b> {@code im:read:detail:{msgId}:{userId}} —— String，存 {@code userName|avatar|readTime} 快照</li>
 * </ul>
 * 用一段带分隔符的字符串而不是 Hash 存明细，是因为明细只在这一个地方读写，
 * 单 key 一次 GET 比 Hash 的 hgetall 更省一次网络往返，且天然避免了 Hash 序列化器的类型问题。
 *
 * <p>20261020-chenweihua-已读回执改为落库。</p>
 * <p>原实现只写 Redis，实例重启或缓存淘汰后「谁读了我发的消息」就查不到了。
 * 当时没落库是因为历史表 {@code im_msg_read_record.msg_id} 是 int8，
 * 而 {@code im_message.id} 是 varchar(64)，类型不兼容且改表要动生产库结构。
 * 现在按真实类型另建 {@code im_message_read_receipt}，纯新增、不动存量表结构。
 * <b>Redis 不再是唯一副本</b>：写入时两边都写，读取时以数据库为准，
 * 数据库没有的（迁移期历史数据）再回退 Redis，兼容平滑。</p>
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

    /**
     * 20261020-chenweihua-回执落库用的 Mapper。
     * <p>Redis 里的回执会随实例重启/缓存淘汰消失，「谁读了我发的消息」查不到就等于没有。
     * 这里是权威副本，Redis 退化为缓存。</p>
     */
    private final ImMessageReadReceiptMapper receiptMapper;

    @Override
    public void recordRead(String msgId, String userId, String userName, String avatar) {
        if (msgId == null || msgId.isBlank() || userId == null || userId.isBlank()) return;
        // 20261020-chenweihua-先落库：Redis 里的回执会随实例重启/缓存淘汰消失，
        // 「谁读了我发的消息」查不到就等于没有。写库失败只记日志，不阻断标记已读主流程。
        persistToDatabase(msgId, userId, userName, avatar);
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
        // 20261020-chenweihua-先读库：库里有就是权威值（Redis 只是缓存，可能已被淘汰）
        List<Map<String, Object>> fromDb = loadReadersFromDb(Collections.singletonList(msgId)).get(msgId);
        if (fromDb != null && !fromDb.isEmpty()) {
            return fromDb;
        }
        // 库里没有 → 回退 Redis（兼容迁移期历史数据）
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

        // 20261020-chenweihua-先查库：一次查询覆盖所有消息，库里有记录的直接用库里的
        Map<String, List<Map<String, Object>>> fromDb = loadReadersFromDb(validIds);
        List<String> redisIds = new ArrayList<>();
        for (String msgId : validIds) {
            List<Map<String, Object>> readers = fromDb.get(msgId);
            if (readers != null) {
                result.put(msgId, readers);
            } else {
                redisIds.add(msgId);
            }
        }
        if (redisIds.isEmpty()) {
            return result;
        }
        // 库里没有的（迁移期历史数据仍在 Redis）走原来的 Redis 批量路径
        result.putAll(listReadersFromRedis(redisIds));
        return result;
    }

    /**
     * 20261020-chenweihua-原 Redis 批量查询逻辑，拆为私有方法。
     *
     * <p>回执落库后 Redis 退化为缓存：只有数据库里查不到的消息才需要回退到这里，
     * 用于兼容迁移期仍只存在 Redis 的历史数据。</p>
     */
    private Map<String, List<Map<String, Object>>> listReadersFromRedis(List<String> validIds) {
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();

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
        // 20261020-chenweihua-同步删库里的回执：消息撤回/删除后不该再查到已读人
        try {
            receiptMapper.deleteByMsgId(msgId);
        } catch (Exception e) {
            log.warn("[IM-ReadRecord] 删除已读回执(库)失败: msgId={}, err={}", msgId, e.getMessage());
        }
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

    /**
     * 20261020-chenweihua-回执落库。
     *
     * <p>幂等：同一 (msg_id, user_id) 已存在时只更新阅读时间与昵称快照，不重复插入；
     * 表上有唯一索引 {@code uk_im_message_read_receipt} 兜底，
     * 并发下若撞唯一约束说明数据已在库里，按成功处理。</p>
     */
    private void persistToDatabase(String msgId, String userId, String userName, String avatar) {
        Long readerId = parseUserId(userId);
        if (readerId == null) {
            // 用户ID 不是数字（理论上不会，sys_user.user_id 是 bigint）时无法落库，
            // 保留 Redis 记录即可，不让整条「标记已读」流程失败
            log.warn("[IM-ReadRecord] 用户ID非数字，跳过落库: userId={}", userId);
            return;
        }
        try {
            ImMessageReadReceiptPO existing = receiptMapper.selectOne(
                    new LambdaQueryWrapper<ImMessageReadReceiptPO>()
                            .eq(ImMessageReadReceiptPO::getMsgId, msgId)
                            .eq(ImMessageReadReceiptPO::getUserId, readerId)
                            .last("LIMIT 1"));
            if (existing != null) {
                existing.setUserName(userName == null ? "" : userName);
                existing.setUserAvatar(avatar == null ? "" : avatar);
                existing.setReadTime(LocalDateTime.now());
                receiptMapper.updateById(existing);
                return;
            }
            ImMessageReadReceiptPO created = new ImMessageReadReceiptPO();
            created.setMsgId(msgId);
            created.setUserId(readerId);
            created.setUserName(userName == null ? "" : userName);
            created.setUserAvatar(avatar == null ? "" : avatar);
            created.setReadTime(LocalDateTime.now());
            receiptMapper.insert(created);
        } catch (DuplicateKeyException e) {
            log.debug("[IM-ReadRecord] 回执并发写入命中唯一索引: msgId={}, userId={}", msgId, userId);
        } catch (Exception e) {
            // 已读回执属于旁路数据，写库失败不能阻断标记已读主流程
            log.error("[IM-ReadRecord] 回执落库失败: msgId={}, userId={}, err={}", msgId, userId, e.getMessage());
        }
    }

    /**
     * 20261020-chenweihua-批量读库。
     *
     * <p>返回的 map <b>只包含查到的 msgId</b>：查不到就不 put。
     * 这样调用方能区分「这条消息没有回执」与「这条消息有回执但列表为空」，
     * 前者才需要回退 Redis —— 否则库刚上线、历史数据还在 Redis 时，
     * 迁移期已读人会被当成「没人读过」直接显示为空。</p>
     */
    private Map<String, List<Map<String, Object>>> loadReadersFromDb(List<String> msgIds) {
        Map<String, List<Map<String, Object>>> byMsgId = new LinkedHashMap<>();
        if (msgIds == null || msgIds.isEmpty()) {
            return byMsgId;
        }
        List<ImMessageReadReceiptPO> rows;
        try {
            rows = receiptMapper.selectByMsgIds(msgIds);
        } catch (Exception e) {
            log.error("[IM-ReadRecord] 批量读取已读回执(库)失败，回退 Redis: count={}, err={}",
                    msgIds.size(), e.getMessage());
            return byMsgId;
        }
        if (rows == null || rows.isEmpty()) {
            return byMsgId;
        }
        for (ImMessageReadReceiptPO row : rows) {
            if (row == null || row.getMsgId() == null) {
                continue;
            }
            byMsgId.computeIfAbsent(row.getMsgId(), k -> new ArrayList<>()).add(toReaderMap(row));
        }
        // 按阅读时间升序：Redis 版返回的是 Set 的无序结果，这里给出稳定顺序，
        // 前端「已读详情」的展示顺序才不会每次刷新都跳
        for (List<Map<String, Object>> readers : byMsgId.values()) {
            readers.sort(Comparator.comparingLong(reader -> toLong(reader.get("readTime"))));
        }
        return byMsgId;
    }

    /**
     * 20261020-chenweihua-库里的一行回执 → 前端 ReadRecord 结构，字段与 Redis 版完全一致。
     */
    private Map<String, Object> toReaderMap(ImMessageReadReceiptPO row) {
        Map<String, Object> reader = new LinkedHashMap<>();
        // id 用「msgId:userId」合成，保证跨消息拍平后 key 仍然唯一
        reader.put("id", row.getMsgId() + ":" + row.getUserId());
        reader.put("msgId", row.getMsgId());
        reader.put("userId", String.valueOf(row.getUserId()));
        reader.put("userName", row.getUserName() == null ? "" : row.getUserName());
        reader.put("userAvatar", row.getUserAvatar() == null ? "" : row.getUserAvatar());
        reader.put("readTime", toEpochMilli(row.getReadTime()));
        return reader;
    }

    /**
     * 20261020-chenweihua-LocalDateTime → 毫秒数值。
     *
     * <p>表列是 without time zone，存的是本地时间，回落成毫秒时用系统默认时区，
     * 与 Redis 版写入的 {@code System.currentTimeMillis()} 口径一致。</p>
     */
    private long toEpochMilli(LocalDateTime readTime) {
        if (readTime == null) {
            return 0L;
        }
        return readTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private Long parseUserId(String userId) {
        try {
            return Long.valueOf(userId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return 0L;
    }
}
