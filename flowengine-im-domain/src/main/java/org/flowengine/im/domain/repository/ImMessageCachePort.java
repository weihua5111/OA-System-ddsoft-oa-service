package org.flowengine.im.domain.repository;

import java.util.List;
import java.util.Map;

/** 消息缓存端口，隔离 Redis 实现与 application。 */
public interface ImMessageCachePort {
    void cacheChatHistory(String userId, String toUserId, String type, List<?> messages, long ttl);
    List<Object> getCachedChatHistory(String userId, String toUserId, String type);
    void invalidateChatHistory(String userId, String toUserId, String type);
    void invalidateChatHistoryBoth(String userId, String toUserId, String type);
    void cacheUnreadCount(String userId, String sessionId, long count);
    Map<String, String[]> getCachedUserInfos(List<String> userIds);
    void cacheUserInfos(Map<String, String[]> userInfos);
    Map<String, String[]> getCachedGroupInfos(List<String> groupIds);
    void cacheGroupInfos(Map<String, String[]> groupInfos);
}
