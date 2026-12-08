package org.flowengine.im.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.row.ImMessageFavorite;
import org.flowengine.im.domain.repository.ImMessageFavoriteStorePort;
import org.flowengine.im.infrastructure.mapper.ImMessageFavoriteMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessageFavoritePO;
import org.springframework.stereotype.Repository;

import java.util.List;

/** 收藏端口适配器。 */
@Repository
@RequiredArgsConstructor
public class ImMessageFavoriteStorePortAdapter implements ImMessageFavoriteStorePort {
    private final ImMessageFavoriteMapper mapper;

    @Override public int insert(ImMessageFavorite favorite) { return mapper.insert((ImMessageFavoritePO) favorite); }
    @Override public int deleteByIdAndUserId(String id, String userId) { return mapper.deleteByIdAndUserId(id, userId); }
    @Override public int deleteByUserIdAndMsgId(String userId, String msgId) { return mapper.deleteByUserIdAndMsgId(userId, msgId); }
    @Override public List<ImMessageFavorite> selectByUserId(String userId, int limit, long offset) {
        return mapper.selectByUserId(userId, limit, offset).stream().map(r -> (ImMessageFavorite) r).toList();
    }
    @Override public ImMessageFavorite selectByUserIdAndMsgId(String userId, String msgId) { return mapper.selectByUserIdAndMsgId(userId, msgId); }
    @Override public int countByUserIdAndMsgId(String userId, String msgId) { return mapper.countByUserIdAndMsgId(userId, msgId); }
    @Override public long countByUserId(String userId) { return mapper.countByUserId(userId); }
    @Override public ImMessageFavorite create() { return new ImMessageFavoritePO(); }
    @Override public ImMessageFavorite createFavorite(String id, String userId, String msgId, String sessionId, String sessionType, String sessionName, String content, String contentType, String senderId, String senderName, String senderAvatar, java.time.LocalDateTime favoriteTime, java.time.LocalDateTime createTime) {
        ImMessageFavoritePO po = new ImMessageFavoritePO();
        po.setId(id); po.setUserId(userId); po.setMsgId(msgId); po.setSessionId(sessionId); po.setSessionType(sessionType); po.setSessionName(sessionName);
        po.setContent(content); po.setContentType(contentType); po.setSenderId(senderId); po.setSenderName(senderName); po.setSenderAvatar(senderAvatar);
        po.setFavoriteTime(favoriteTime); po.setCreateTime(createTime);
        return po;
    }
}
