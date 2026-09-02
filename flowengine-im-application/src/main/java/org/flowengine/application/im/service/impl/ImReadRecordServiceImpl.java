package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImReadRecordService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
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

            List<Map<String, Object>> readers = new ArrayList<>(userIds.size());
            for (Object raw : userIds) {
                String userId = String.valueOf(raw);
                Map<String, Object> reader = new LinkedHashMap<>();
                // id 用「msgId:userId」合成，保证跨消息拍平后 key 仍然唯一
                reader.put("id", msgId + ":" + userId);
                reader.put("msgId", msgId);
                reader.put("userId", userId);
                parseDetail(msgId, userId, reader);
                readers.add(reader);
            }
            return readers;
        } catch (Exception e) {
            log.error("[IM-ReadRecord] 查询已读人员失败: msgId={}, err={}", msgId, e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public void remove(String msgId) {
        if (msgId == null || msgId.isBlank()) return;
        try {
            for (Map<String, Object> reader : listReaders(msgId)) {
                Object userId = reader.get("userId");
                if (userId != null) {
                    imRedisTemplate.delete(DETAIL_PREFIX + msgId + ":" + userId);
                }
            }
            imRedisTemplate.delete(USERS_PREFIX + msgId);
        } catch (Exception e) {
            log.warn("[IM-ReadRecord] 删除已读记录失败: msgId={}, err={}", msgId, e.getMessage());
        }
    }

    /** 读取并拆分明细快照，缺失时补默认值，保证前端拿到结构完整的对象。 */
    private void parseDetail(String msgId, String userId, Map<String, Object> target) {
        String userName = "";
        String avatar = "";
        long readTime = 0L;
        try {
            Object raw = imRedisTemplate.opsForValue().get(DETAIL_PREFIX + msgId + ":" + userId);
            if (raw != null) {
                String[] parts = String.valueOf(raw).split(DETAIL_SEP, -1);
                if (parts.length > 0) userName = parts[0];
                if (parts.length > 1) avatar = parts[1];
                if (parts.length > 2) {
                    try {
                        readTime = Long.parseLong(parts[2]);
                    } catch (NumberFormatException ignored) {
                        readTime = 0L;
                    }
                }
            }
        } catch (Exception e) {
            log.debug("[IM-ReadRecord] 明细读取异常: msgId={}, userId={}, err={}", msgId, userId, e.getMessage());
        }
        target.put("userName", userName);
        // 字段名对齐前端 ReadRecord.userAvatar（不是 avatar）
        target.put("userAvatar", avatar);
        // readTime 用毫秒数值，前端 new Date(数字) 可直接解析；返回字符串反而会解析成 Invalid Date
        target.put("readTime", readTime);
    }
}
