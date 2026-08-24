package org.flowengine.im.infrastructure.cache;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * IM消息缓存服务
 * <p>
 * 【2026-08-08 修复】注入 {@code imRedisTemplate}（GenericJackson2JsonRedisSerializer，能正确序列化 List/对象），
 * 而不是默认的 {@code redisTemplate} Bean —— 因为 {@code flowengine-common-web/HttpClientConfig} 覆盖了
 * 默认 redisTemplate 的 value 序列化器为 StringRedisSerializer，导致写入 List<MessageDTO> 时抛
 * {@code ClassCastException: ListN cannot be cast to String}（StringRedisSerializer.serialize 仅接收 String）。
 *
 * @author 陈伟华
 */
@Slf4j
@Service
public class ImMessageCacheService {

    /**
     * 【2026-08-08 修复】必须用 imRedisTemplate（JSON 序列化器），不是默认 redisTemplate。
     */
    private final RedisTemplate<String, Object> redisTemplate;

    public ImMessageCacheService(@Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    private static final String MSG_KEY_PREFIX = "im:msg:";
    private static final String SESSION_LIST_KEY_PREFIX = "im:session:list:";
    private static final String UNREAD_COUNT_KEY_PREFIX = "im:unread:";
    private static final String ONLINE_KEY_PREFIX = "im:online:";
    private static final String CHAT_HISTORY_KEY_PREFIX = "im:chat:history:";
    private static final String GROUP_MEMBERS_KEY_PREFIX = "im:group:members:";

    public void cacheMessage(String msgId, Object message) {
        redisTemplate.opsForValue().set(MSG_KEY_PREFIX + msgId, message, 7, TimeUnit.DAYS);
    }

    public Object getCachedMessage(String msgId) {
        return redisTemplate.opsForValue().get(MSG_KEY_PREFIX + msgId);
    }

    public void evictMessage(String msgId) {
        redisTemplate.delete(MSG_KEY_PREFIX + msgId);
    }

    public void evictSessionList(String userId) {
        redisTemplate.delete(SESSION_LIST_KEY_PREFIX + userId);
    }

    public void evictUnreadCount(String userId, String sessionId) {
        String key = UNREAD_COUNT_KEY_PREFIX + userId + ":" + sessionId;
        redisTemplate.delete(key);
    }

    public void evictChatHistory(String userId, String toUserId, String type) {
        String key = CHAT_HISTORY_KEY_PREFIX + userId + ":" + toUserId + ":" + type;
        redisTemplate.delete(key);
    }

    /**
     * 缓存聊天记录
     *
     * @param userId    当前用户ID
     * @param toUserId  聊天对象用户ID
     * @param type      聊天类型
     * @param messages  消息列表
     * @param ttl       缓存过期时间（秒），默认5分钟
     */
    @SuppressWarnings("unchecked")
    public void cacheChatHistory(String userId, String toUserId, String type, List<?> messages, long ttl) {
        String key = CHAT_HISTORY_KEY_PREFIX + userId + ":" + toUserId + ":" + type;
        long expireTime = ttl > 0 ? ttl : 300L; // 默认5分钟
        redisTemplate.opsForValue().set(key, messages, expireTime, TimeUnit.SECONDS);
        log.debug("[Cache] 缓存聊天记录: key={}, count={}, ttl={}s", key, messages.size(), expireTime);
    }

    /**
     * 获取缓存的聊天记录
     *
     * @param userId   当前用户ID
     * @param toUserId 聊天对象用户ID
     * @param type     聊天类型
     * @return 缓存的消息列表，未命中返回null
     */
    @SuppressWarnings("unchecked")
    public List<Object> getCachedChatHistory(String userId, String toUserId, String type) {
        String key = CHAT_HISTORY_KEY_PREFIX + userId + ":" + toUserId + ":" + type;
        Object cached;
        try {
            cached = redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            // 【2026-08-08 防御】Redis 反序列化异常时清理这个 key 并返回 null 走 DB 重新查
            log.warn("[Cache] 聊天记录缓存读取失败，失效 key 走 DB 重查: key={}, err={}", key, e.getMessage());
            try { redisTemplate.delete(key); } catch (Exception ignored) {}
            return null;
        }
        if (cached != null) {
            if (!(cached instanceof List)) {
                // 【2026-08-08 防御】类型不匹配（缓存里塞了非 List 数据），清理 key
                log.warn("[Cache] 聊天记录缓存类型不匹配，期望 List 实际 {}，失效 key 走 DB: key={}",
                        cached.getClass().getName(), key);
                try { redisTemplate.delete(key); } catch (Exception ignored) {}
                return null;
            }
            log.debug("[Cache] 命中聊天记录缓存: key={}", key);
            return (List<Object>) cached;
        }
        log.debug("[Cache] 未命中聊天记录缓存: key={}", key);
        return null;
    }

    /**
     * 使聊天记录缓存失效
     *
     * @param userId   当前用户ID
     * @param toUserId 聊天对象用户ID
     * @param type     聊天类型
     */
    public void invalidateChatHistory(String userId, String toUserId, String type) {
        String key = CHAT_HISTORY_KEY_PREFIX + userId + ":" + toUserId + ":" + type;
        redisTemplate.delete(key);
        log.debug("[Cache] 失效聊天记录缓存: key={}", key);
    }

    /**
     * 失效双方聊天记录缓存（双向失效）
     */
    public void invalidateChatHistoryBoth(String userId, String toUserId, String type) {
        invalidateChatHistory(userId, toUserId, type);
        invalidateChatHistory(toUserId, userId, type);
    }

    public void evictGroupMembers(String groupId) {
        redisTemplate.delete(GROUP_MEMBERS_KEY_PREFIX + groupId);
    }

    public Long getCachedUnreadCount(String userId, String sessionId) {
        String key = UNREAD_COUNT_KEY_PREFIX + userId + ":" + sessionId;
        Object value = redisTemplate.opsForValue().get(key);
        if (value != null) {
            return Long.parseLong(value.toString());
        }
        return null;
    }

    public void cacheUnreadCount(String userId, String sessionId, long count) {
        String key = UNREAD_COUNT_KEY_PREFIX + userId + ":" + sessionId;
        redisTemplate.opsForValue().set(key, count, Duration.ofDays(30));
    }

    /**
     * 增加会话未读计数
     */
    public void incrementUnreadCount(String userId, String sessionId, long delta) {
        String key = UNREAD_COUNT_KEY_PREFIX + userId + ":" + sessionId;
        redisTemplate.opsForValue().increment(key, delta);
        redisTemplate.expire(key, Duration.ofDays(30));
    }

    /**
     * 减少会话未读计数
     */
    public Long decrementUnreadCount(String userId, String sessionId, long delta) {
        String key = UNREAD_COUNT_KEY_PREFIX + userId + ":" + sessionId;
        Long newValue = redisTemplate.opsForValue().decrement(key, delta);
        // 确保不会变成负数
        if (newValue != null && newValue < 0) {
            redisTemplate.opsForValue().set(key, 0L, Duration.ofDays(30));
            return 0L;
        }
        redisTemplate.expire(key, Duration.ofDays(30));
        return newValue;
    }

    public boolean isUserOnline(String userId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(ONLINE_KEY_PREFIX + userId));
    }
}
