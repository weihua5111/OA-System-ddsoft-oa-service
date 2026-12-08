package org.flowengine.im.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.repository.ImMessageCachePort;
import org.flowengine.im.infrastructure.cache.ImMessageCacheService;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** 缓存端口适配器，保留原 RedisTemplate 与序列化器口径。 */
@Repository
@RequiredArgsConstructor
public class ImMessageCachePortAdapter implements ImMessageCachePort {
    private final ImMessageCacheService cache;

    @Override public void cacheChatHistory(String userId, String toUserId, String type, List<?> messages, long ttl) {
        cache.cacheChatHistory(userId, toUserId, type, messages, ttl);
    }
    @Override public List<Object> getCachedChatHistory(String userId, String toUserId, String type) {
        return cache.getCachedChatHistory(userId, toUserId, type);
    }
    @Override public void invalidateChatHistory(String userId, String toUserId, String type) {
        cache.invalidateChatHistory(userId, toUserId, type);
    }
    @Override public void invalidateChatHistoryBoth(String userId, String toUserId, String type) {
        cache.invalidateChatHistoryBoth(userId, toUserId, type);
    }
    @Override public void cacheUnreadCount(String userId, String sessionId, long count) {
        cache.cacheUnreadCount(userId, sessionId, count);
    }
    @Override public Map<String, String[]> getCachedUserInfos(List<String> userIds) { return cache.getCachedUserInfos(userIds); }
    @Override public void cacheUserInfos(Map<String, String[]> userInfos) { cache.cacheUserInfos(userInfos); }
    @Override public Map<String, String[]> getCachedGroupInfos(List<String> groupIds) { return cache.getCachedGroupInfos(groupIds); }
    @Override public void cacheGroupInfos(Map<String, String[]> groupInfos) { cache.cacheGroupInfos(groupInfos); }
}
