package org.flowengine.im.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.row.ImMessageMention;
import org.flowengine.im.domain.repository.ImMessageMentionStorePort;
import org.flowengine.im.infrastructure.mapper.ImMessageMentionMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessageMentionPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/** 把领域端口委托给现有 Mapper，SQL 与映射保持不变。 */
@Repository
@RequiredArgsConstructor
public class ImMessageMentionStorePortAdapter implements ImMessageMentionStorePort {
    private final ImMessageMentionMapper mapper;

    @Override public int batchInsert(List<ImMessageMention> mentions) {
        return mapper.batchInsert(mentions.stream().map(ImMessageMentionPO.class::cast).toList());
    }
    @Override public List<ImMessageMention> selectByUser(Long userId, boolean onlyUnread, int offset, int limit) {
        return mapper.selectByUser(userId, onlyUnread, offset, limit).stream().map(r -> (ImMessageMention) r).toList();
    }
    @Override public long countByUser(Long userId, boolean onlyUnread) { return mapper.countByUser(userId, onlyUnread); }
    @Override public int markReadBySession(Long userId, String sessionId) { return mapper.markReadBySession(userId, sessionId); }
    @Override public int softDeleteByMessage(String messageId) { return mapper.softDeleteByMessage(messageId); }
    @Override public List<ImMessageMention> selectUnreadTargetsOfMessage(String messageId) {
        return mapper.selectUnreadTargetsOfMessage(messageId).stream().map(r -> (ImMessageMention) r).toList();
    }
    @Override public int countUnreadBySession(Long userId, String sessionId) { return mapper.countUnreadBySession(userId, sessionId); }
    @Override public ImMessageMention create() { return new ImMessageMentionPO(); }
    @Override public ImMessageMention createMention(String id, String messageId, String sessionId, String groupId, String chatType, Long userId, Long fromUserId, String fromUserName, String mentionType, String isRead, java.time.LocalDateTime createTime) {
        ImMessageMentionPO po = new ImMessageMentionPO();
        po.setId(id); po.setMessageId(messageId); po.setSessionId(sessionId); po.setGroupId(groupId); po.setChatType(chatType);
        po.setUserId(userId); po.setFromUserId(fromUserId); po.setFromUserName(fromUserName); po.setMentionType(mentionType);
        po.setIsRead(isRead); po.setCreateTime(createTime);
        return po;
    }
}
