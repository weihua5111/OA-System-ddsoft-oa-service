package org.flowengine.im.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.row.ImSession;
import org.flowengine.im.domain.repository.ImSessionStorePort;
import org.flowengine.im.infrastructure.mapper.ImSessionMapper;
import org.flowengine.im.infrastructure.persistence.po.ImSessionPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/** 会话端口适配器；Mapper 的自定义 SQL 与 BaseMapper 方法原样转发。 */
@Repository
@RequiredArgsConstructor
public class ImSessionStorePortAdapter implements ImSessionStorePort {
    private final ImSessionMapper mapper;

    @Override public int insert(ImSession session) { return mapper.insert((ImSessionPO) session); }
    @Override public int updateById(ImSession session) { return mapper.updateById((ImSessionPO) session); }
    @Override public ImSession selectByOwnerAndTarget(String ownerId, String targetUserId) { return mapper.selectByOwnerAndTarget(ownerId, targetUserId); }
    @Override public ImSession selectByOwnerAndTargetGroup(String ownerId, String groupId) { return mapper.selectByOwnerAndTargetGroup(ownerId, groupId); }
    @Override public List<ImSession> selectGroupSessionsByOwners(String groupId, List<String> ownerIds) {
        return mapper.selectGroupSessionsByOwners(groupId, ownerIds).stream().map(r -> (ImSession) r).toList();
    }
    @Override public void incrementUnreadCount(String sessionId) { mapper.incrementUnreadCount(sessionId); }
    @Override public void resetUnreadCount(String sessionId) { mapper.resetUnreadCount(sessionId); }
    @Override public void setUnreadCount(String sessionId, int count) { mapper.setUnreadCount(sessionId, count); }
    @Override public void batchIncrementUnreadCount(List<String> sessionIds) { mapper.batchIncrementUnreadCount(sessionIds); }
    @Override public void incrementMentionUnread(String sessionId) { mapper.incrementMentionUnread(sessionId); }
    @Override public void batchIncrementMentionUnread(List<String> sessionIds) { mapper.batchIncrementMentionUnread(sessionIds); }
    @Override public void resetMentionUnread(String sessionId) { mapper.resetMentionUnread(sessionId); }
    @Override public void setMentionUnread(String sessionId, int count) { mapper.setMentionUnread(sessionId, count); }
    @Override public void markCleared(String sessionId) { mapper.markCleared(sessionId); }
    @Override public void batchUpdateLastMessage(List<String> sessionIds, String lastMessageId, String lastMessageContent, String lastMessageType) {
        mapper.batchUpdateLastMessage(sessionIds, lastMessageId, lastMessageContent, lastMessageType);
    }
    @Override public ImSession create() { return new ImSessionPO(); }
}
