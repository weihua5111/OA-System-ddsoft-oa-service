package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.row.ImMessageMention;

import java.util.List;

/** @Mention 行存储端口，签名与现有 Mapper 等价，隔离 application 对 infrastructure 的依赖。 */
public interface ImMessageMentionStorePort {
    int batchInsert(List<ImMessageMention> mentions);
    List<ImMessageMention> selectByUser(Long userId, boolean onlyUnread, int offset, int limit);
    long countByUser(Long userId, boolean onlyUnread);
    int markReadBySession(Long userId, String sessionId);
    int softDeleteByMessage(String messageId);
    List<ImMessageMention> selectUnreadTargetsOfMessage(String messageId);
    int countUnreadBySession(Long userId, String sessionId);
    ImMessageMention create();
    ImMessageMention createMention(String id, String messageId, String sessionId, String groupId, String chatType, Long userId, Long fromUserId, String fromUserName, String mentionType, String isRead, java.time.LocalDateTime createTime);
}
