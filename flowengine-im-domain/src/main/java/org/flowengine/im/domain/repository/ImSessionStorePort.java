package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.row.ImSession;

import java.util.List;

/** 会话行存储端口，只暴露 im-application 实际调用到的 Mapper 方法。 */
public interface ImSessionStorePort {
    int insert(ImSession session);
    int updateById(ImSession session);
    ImSession selectByOwnerAndTarget(String ownerId, String targetUserId);
    ImSession selectByOwnerAndTargetGroup(String ownerId, String groupId);
    List<ImSession> selectGroupSessionsByOwners(String groupId, List<String> ownerIds);
    void incrementUnreadCount(String sessionId);
    void resetUnreadCount(String sessionId);
    void setUnreadCount(String sessionId, int count);
    void batchIncrementUnreadCount(List<String> sessionIds);
    void incrementMentionUnread(String sessionId);
    void batchIncrementMentionUnread(List<String> sessionIds);
    void resetMentionUnread(String sessionId);
    void setMentionUnread(String sessionId, int count);
    void markCleared(String sessionId);
    void batchUpdateLastMessage(List<String> sessionIds, String lastMessageId,
                                String lastMessageContent, String lastMessageType);
    ImSession create();
}
