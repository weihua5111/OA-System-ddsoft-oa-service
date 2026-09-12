package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageFavoriteDTO;

import java.util.List;

/**
 * 消息收藏应用服务接口
 *
 * @author 陈伟华
 */
public interface ImFavoriteApplicationService {

    boolean addFavorite(String msgId);

    boolean removeFavorite(String id);

    boolean removeFavoriteByMsgId(String msgId);

    List<MessageFavoriteDTO> getFavoriteList(Integer page, Integer pageSize);

    boolean isFavorited(String msgId);
}
