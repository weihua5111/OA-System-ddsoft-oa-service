package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImTypingService;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * IM 正在输入状态服务实现
 * <p>
 * Redis TTL 临时存储 + Set 索引（避免 KEYS）+ RealtimePush 推送。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ImTypingServiceImpl implements ImTypingService {

    private final StringRedisTemplate stringRedisTemplate;
    private final ImRealtimePushService realtimePushService;
    private final ImGroupMemberRepository groupMemberRepository;

    private static final String TYPING_KEY_PREFIX = "im:typing:";
    private static final String TYPING_IDX_PREFIX = "im:typing:idx:";
    private static final long TYPING_TTL_SECONDS = 5L;

    @Override
    public void startTyping(String fromUserId, String toUserId, String sessionType) {
        if (fromUserId == null || fromUserId.isBlank() || toUserId == null || toUserId.isBlank()) {
            return;
        }
        String type = normalizeSessionType(sessionType);

        try {
            String key = buildTypingKey(fromUserId, toUserId, type);
            String idx = buildTypingIndexKey(toUserId, type);
            stringRedisTemplate.opsForValue().set(
                    key, String.valueOf(System.currentTimeMillis()), TYPING_TTL_SECONDS, TimeUnit.SECONDS);
            stringRedisTemplate.opsForSet().add(idx, fromUserId);
            stringRedisTemplate.expire(idx, TYPING_TTL_SECONDS + 1, TimeUnit.SECONDS);
            pushTyping(fromUserId, toUserId, type, true);
            log.debug("[Typing] 开始输入: from={}, to={}, type={}", fromUserId, toUserId, type);
        } catch (Exception e) {
            log.error("[Typing] 开始输入失败: from={}, to={}, type={}", fromUserId, toUserId, type, e);
        }
    }

    @Override
    public void stopTyping(String fromUserId, String toUserId, String sessionType) {
        if (fromUserId == null || fromUserId.isBlank() || toUserId == null || toUserId.isBlank()) {
            return;
        }
        String type = normalizeSessionType(sessionType);

        try {
            String key = buildTypingKey(fromUserId, toUserId, type);
            String idx = buildTypingIndexKey(toUserId, type);
            stringRedisTemplate.delete(key);
            stringRedisTemplate.opsForSet().remove(idx, fromUserId);
            pushTyping(fromUserId, toUserId, type, false);
            log.debug("[Typing] 停止输入: from={}, to={}, type={}", fromUserId, toUserId, type);
        } catch (Exception e) {
            log.error("[Typing] 停止输入失败: from={}, to={}, type={}", fromUserId, toUserId, type, e);
        }
    }

    @Override
    public Map<String, Long> getTypingUsers(String userId, String sessionId, String sessionType) {
        Map<String, Long> typingUsers = new HashMap<>();
        if (userId == null || userId.isBlank() || sessionId == null || sessionId.isBlank()) {
            return typingUsers;
        }
        String type = normalizeSessionType(sessionType);

        try {
            String idx = buildTypingIndexKey(sessionId, type);
            Set<String> fromIds = stringRedisTemplate.opsForSet().members(idx);
            if (fromIds == null || fromIds.isEmpty()) {
                return typingUsers;
            }
            for (String fromUserId : fromIds) {
                if (fromUserId == null || fromUserId.equals(userId)) {
                    continue;
                }
                String key = buildTypingKey(fromUserId, sessionId, type);
                String value = stringRedisTemplate.opsForValue().get(key);
                if (value == null) {
                    stringRedisTemplate.opsForSet().remove(idx, fromUserId);
                    continue;
                }
                try {
                    typingUsers.put(fromUserId, Long.parseLong(value));
                } catch (NumberFormatException e) {
                    log.warn("[Typing] 解析时间戳失败: key={}, value={}", key, value);
                }
            }
            log.debug("[Typing] 查询正在输入用户: userId={}, sessionId={}, count={}",
                    userId, sessionId, typingUsers.size());
        } catch (Exception e) {
            log.error("[Typing] 查询正在输入用户失败: userId={}, sessionId={}", userId, sessionId, e);
        }

        return typingUsers;
    }

    @Override
    public void cleanupExpiredTyping() {
        log.debug("[Typing] 清理过期typing状态（备用方案）");
    }

    private void pushTyping(String fromUserId, String toUserId, String sessionType, boolean isTyping) {
        if ("group".equals(sessionType)) {
            pushToGroupMembers(fromUserId, toUserId, sessionType, isTyping);
            return;
        }
        realtimePushService.pushTypingEvent(toUserId, fromUserId, sessionType, isTyping, fromUserId);
    }

    private void pushToGroupMembers(String fromUserId, String groupId, String sessionType, boolean isTyping) {
        try {
            List<ImGroupMember> members = groupMemberRepository.findByGroupId(groupId);
            if (members == null || members.isEmpty()) {
                log.warn("[Typing] 群成员为空: groupId={}", groupId);
                return;
            }
            for (ImGroupMember member : members) {
                String memberId = String.valueOf(member.getUserId());
                if (memberId.equals(fromUserId)) {
                    continue;
                }
                realtimePushService.pushTypingEvent(memberId, fromUserId, sessionType, isTyping, groupId);
            }
        } catch (Exception e) {
            log.error("[Typing] 群推送失败: groupId={}, from={}", groupId, fromUserId, e);
        }
    }

    private String buildTypingKey(String fromUserId, String toUserId, String sessionType) {
        return TYPING_KEY_PREFIX + sessionType + ":" + toUserId + ":" + fromUserId;
    }

    private String buildTypingIndexKey(String sessionId, String sessionType) {
        return TYPING_IDX_PREFIX + sessionType + ":" + sessionId;
    }

    private static String normalizeSessionType(String sessionType) {
        if (sessionType == null || sessionType.isBlank()) {
            return "friend";
        }
        String t = sessionType.trim().toLowerCase();
        if ("group".equals(t) || "groupchat".equals(t)) {
            return "group";
        }
        return "friend";
    }
}
