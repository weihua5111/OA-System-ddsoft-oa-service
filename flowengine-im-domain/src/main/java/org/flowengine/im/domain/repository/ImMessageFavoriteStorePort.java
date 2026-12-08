package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.row.ImMessageFavorite;

import java.util.List;

/** 收藏行存储端口。 */
public interface ImMessageFavoriteStorePort {
    int insert(ImMessageFavorite favorite);
    int deleteByIdAndUserId(String id, String userId);
    int deleteByUserIdAndMsgId(String userId, String msgId);
    List<ImMessageFavorite> selectByUserId(String userId, int limit, long offset);
    ImMessageFavorite selectByUserIdAndMsgId(String userId, String msgId);
    int countByUserIdAndMsgId(String userId, String msgId);
    long countByUserId(String userId);
    ImMessageFavorite create();
    ImMessageFavorite createFavorite(String id, String userId, String msgId, String sessionId, String sessionType, String sessionName, String content, String contentType, String senderId, String senderName, String senderAvatar, java.time.LocalDateTime favoriteTime, java.time.LocalDateTime createTime);
}
