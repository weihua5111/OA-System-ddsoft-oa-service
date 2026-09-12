package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisTemplate;
import org.flowengine.im.infrastructure.cache.ImMessageCacheService;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * IM Read Receipt Cache Service（遗留 STOMP 回执推送）
 * <p>
 * 20260912：仅 {@code flowengine.im.legacy-stomp-enabled=true} 时启用。
 *
 * @author 陈伟华
 * @deprecated 已读回执走主路径 realtime push
 */
@Deprecated
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.im", name = "legacy-stomp-enabled", havingValue = "true")
public class ImReadReceiptCacheService {
    private static final Logger log = LoggerFactory.getLogger(ImReadReceiptCacheService.class);

    private final RedisTemplate<String, Object> imRedisTemplate;
    private final ImAsyncMessageService asyncMessageService;
    private final ImMessageCacheService cacheService;

    // ==================== Key Prefixes ====================

    private static final String KEY_PREFIX = "im:read:";
    private static final String RECEIPT_PREFIX = KEY_PREFIX + "receipt:";
    private static final String UNREAD_PREFIX = KEY_PREFIX + "unread:";

    /** Read receipt cache TTL: 1 hour */
    private static final long RECEIPT_TTL = 60 * 60;

    /** Unread message cache TTL: 30 minutes */
    private static final long UNREAD_MSG_TTL = 30 * 60;

    // ==================== Mark Read ====================

    /**
     * Mark single message as read
     *
     * @param userId   userId
     * @param msgId    messageId
     * @param toUserId senderId
     * @return success
     */
    public boolean markAsRead(String userId, String msgId, String toUserId) {
        try {
            // 1. Save read status to Redis
            String receiptKey = RECEIPT_PREFIX + msgId;
            Map<String, Object> receipt = new HashMap<>();
            receipt.put("msgId", msgId);
            receipt.put("readerId", userId);
            receipt.put("readTime", System.currentTimeMillis());
            receipt.put("toUserId", toUserId);

            imRedisTemplate.opsForValue().set(receiptKey, receipt, RECEIPT_TTL, TimeUnit.SECONDS);

            // 2. Async send read receipt to sender
            asyncMessageService.sendReadReceiptAsync(userId, msgId, toUserId);

            // 3. Update unread count cache
            cacheService.incrementUnreadCount(userId, toUserId, -1);

            log.debug("[IM-ReadReceipt] Mark read: userId={}, msgId={}", userId, msgId);
            return true;
        } catch (Exception e) {
            log.error("[IM-ReadReceipt] Mark read failed: userId={}, msgId={}", userId, msgId, e);
            return false;
        }
    }

    /**
     * Batch mark messages as read
     *
     * @param userId    userId
     * @param msgIds    messageId list
     * @param toUserId  senderId
     * @return success count
     */
    public int batchMarkAsRead(String userId, List<String> msgIds, String toUserId) {
        int successCount = 0;
        for (String msgId : msgIds) {
            if (markAsRead(userId, msgId, toUserId)) {
                successCount++;
            }
        }

        log.info("[IM-ReadReceipt] Batch mark read: userId={}, total={}, success={}",
                userId, msgIds.size(), successCount);
        return successCount;
    }

    /**
     * Mark all messages in session as read
     *
     * @param userId    userId
     * @param toUserId  peer userId/groupId
     * @param chatType  chat type friend/group
     * @param msgIds    messageId list
     * @return success count
     */
    public int markSessionAsRead(String userId, String toUserId, String chatType, List<String> msgIds) {
        try {
            int successCount = 0;

            // Batch process
            for (String msgId : msgIds) {
                // For group chat, send to each sender, for private chat send to toUserId
                String senderId = "group".equals(chatType) ? msgId.split(":")[0] : toUserId;
                if (markAsRead(userId, msgId, senderId)) {
                    successCount++;
                }
            }

            // Clear session unread count
            String unreadKey = UNREAD_PREFIX + userId + ":" + toUserId;
            imRedisTemplate.delete(unreadKey);

            log.info("[IM-ReadReceipt] Mark session read: userId={}, toUserId={}, chatType={}, success={}",
                    userId, toUserId, chatType, successCount);
            return successCount;
        } catch (Exception e) {
            log.error("[IM-ReadReceipt] Mark session read failed: userId={}, toUserId={}", userId, toUserId, e);
            return 0;
        }
    }

    // ==================== Query Read Status ====================

    /**
     * Check if message is read
     *
     * @param msgId messageId
     * @return is read
     */
    public boolean isRead(String msgId) {
        try {
            String receiptKey = RECEIPT_PREFIX + msgId;
            return Boolean.TRUE.equals(imRedisTemplate.hasKey(receiptKey));
        } catch (Exception e) {
            log.error("[IM-ReadReceipt] Check read status failed: msgId={}", msgId, e);
            return false;
        }
    }

    /**
     * Get message read receipt details
     *
     * @param msgId messageId
     * @return read receipt details
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getReadReceipt(String msgId) {
        try {
            String receiptKey = RECEIPT_PREFIX + msgId;
            Object value = imRedisTemplate.opsForValue().get(receiptKey);
            if (value != null) {
                return (Map<String, Object>) value;
            }
            return null;
        } catch (Exception e) {
            log.error("[IM-ReadReceipt] Get read receipt failed: msgId={}", msgId, e);
            return null;
        }
    }

    /**
     * Batch check messages read status
     *
     * @param msgIds messageId list
     * @return read status map
     */
    public Map<String, Boolean> batchCheckRead(List<String> msgIds) {
        Map<String, Boolean> result = new HashMap<>();
        for (String msgId : msgIds) {
            result.put(msgId, isRead(msgId));
        }
        return result;
    }

    // ==================== Unread Count Statistics ====================

    /**
     * Get user unread message count
     *
     * @param userId userId
     * @param toUserId peerId
     * @return unread count
     */
    public long getUnreadCount(String userId, String toUserId) {
        try {
            // First get from cache
            Long cachedCount = cacheService.getCachedUnreadCount(userId, toUserId);
            if (cachedCount != null) {
                return cachedCount;
            }

            // Cache miss, get from Redis
            String unreadKey = UNREAD_PREFIX + userId + ":" + toUserId;
            Object value = imRedisTemplate.opsForValue().get(unreadKey);
            if (value != null) {
                long count = Long.parseLong(value.toString());
                // Write to cache
                cacheService.cacheUnreadCount(userId, toUserId, count);
                return count;
            }
            return 0;
        } catch (Exception e) {
            log.error("[IM-ReadReceipt] Get unread count failed: userId={}, toUserId={}", userId, toUserId, e);
            return 0;
        }
    }

    /**
     * Set unread message count
     *
     * @param userId   userId
     * @param toUserId peerId
     * @param count    unread count
     */
    public void setUnreadCount(String userId, String toUserId, long count) {
        try {
            String unreadKey = UNREAD_PREFIX + userId + ":" + toUserId;
            imRedisTemplate.opsForValue().set(unreadKey, count, UNREAD_MSG_TTL, TimeUnit.SECONDS);
            cacheService.cacheUnreadCount(userId, toUserId, count);
            log.debug("[IM-ReadReceipt] Set unread count: userId={}, toUserId={}, count={}", userId, toUserId, count);
        } catch (Exception e) {
            log.error("[IM-ReadReceipt] Set unread count failed: userId={}, toUserId={}", userId, toUserId, e);
        }
    }

    /**
     * Increase unread message count
     *
     * @param userId   userId
     * @param toUserId peerId
     * @param delta    delta
     * @return new unread count
     */
    public long incrementUnreadCount(String userId, String toUserId, int delta) {
        try {
            String unreadKey = UNREAD_PREFIX + userId + ":" + toUserId;
            Long newCount = imRedisTemplate.opsForValue().increment(unreadKey, delta);
            imRedisTemplate.expire(unreadKey, UNREAD_MSG_TTL, TimeUnit.SECONDS);

            // Update cache
            cacheService.incrementUnreadCount(userId, toUserId, delta);

            return newCount != null ? newCount : 0;
        } catch (Exception e) {
            log.error("[IM-ReadReceipt] Increment unread count failed: userId={}, toUserId={}", userId, toUserId, e);
            return 0;
        }
    }

    /**
     * Clear unread message count
     *
     * @param userId   userId
     * @param toUserId peerId
     */
    public void clearUnreadCount(String userId, String toUserId) {
        try {
            String unreadKey = UNREAD_PREFIX + userId + ":" + toUserId;
            imRedisTemplate.delete(unreadKey);
            cacheService.evictUnreadCount(userId, toUserId);
            log.debug("[IM-ReadReceipt] Clear unread count: userId={}, toUserId={}", userId, toUserId);
        } catch (Exception e) {
            log.error("[IM-ReadReceipt] Clear unread count failed: userId={}, toUserId={}", userId, toUserId, e);
        }
    }

    // ==================== Unread Message List ====================

    /**
     * Cache unread message list
     *
     * @param userId    userId
     * @param toUserId  peerId
     * @param msgIds    unread messageId list
     */
    public void cacheUnreadMessages(String userId, String toUserId, List<String> msgIds) {
        try {
            String key = KEY_PREFIX + "msgs:" + userId + ":" + toUserId;
            imRedisTemplate.opsForList().rightPushAll(key, msgIds);
            imRedisTemplate.expire(key, UNREAD_MSG_TTL, TimeUnit.SECONDS);
            log.debug("[IM-ReadReceipt] Cache unread messages: userId={}, toUserId={}, count={}",
                    userId, toUserId, msgIds.size());
        } catch (Exception e) {
            log.error("[IM-ReadReceipt] Cache unread messages failed: userId={}, toUserId={}", userId, toUserId, e);
        }
    }

    /**
     * Get unread messageId list
     *
     * @param userId   userId
     * @param toUserId peerId
     * @param limit    limit count
     * @return unread messageId list
     */
    @SuppressWarnings("unchecked")
    public List<String> getUnreadMessageIds(String userId, String toUserId, int limit) {
        try {
            String key = KEY_PREFIX + "msgs:" + userId + ":" + toUserId;
            List<Object> msgs = imRedisTemplate.opsForList().range(key, 0, limit - 1);
            if (msgs != null) {
                return msgs.stream().map(Object::toString).toList();
            }
            return Collections.emptyList();
        } catch (Exception e) {
            log.error("[IM-ReadReceipt] Get unread messageIds failed: userId={}, toUserId={}", userId, toUserId, e);
            return Collections.emptyList();
        }
    }
}
