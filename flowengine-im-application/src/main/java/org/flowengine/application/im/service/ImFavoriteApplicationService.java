package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageFavoriteDTO;

import java.util.List;

/**
 * 消息收藏应用服务接口
 *
 * @author 陈伟华
 */
public interface ImFavoriteApplicationService {

    /**
     * 添加收藏
     *
     * @param msgId 消息ID
     * @return 是否成功
     */
    boolean addFavorite(String msgId);

    /**
     * 取消收藏
     *
     * @param id 收藏记录ID
     * @return 是否成功
     */
    boolean removeFavorite(String id);

    /**
     * 获取收藏列表
     *
     * @param page     页码
     * @param pageSize 每页大小
     * @return 收藏列表
     */
    List<MessageFavoriteDTO> getFavoriteList(Integer page, Integer pageSize);

    /**
     * 检查消息是否已收藏
     *
     * @param msgId 消息ID
     * @return 是否已收藏
     */
    boolean isFavorited(String msgId);
}
