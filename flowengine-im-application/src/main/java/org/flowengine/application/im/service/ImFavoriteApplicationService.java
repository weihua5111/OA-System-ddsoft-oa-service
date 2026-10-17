package org.flowengine.application.im.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.application.im.dto.MessageFavoriteDTO;

/**
 * 消息收藏应用服务接口
 *
 * @author 陈伟华
 */
public interface ImFavoriteApplicationService {

    boolean addFavorite(String msgId);

    boolean removeFavorite(String id);

    boolean removeFavoriteByMsgId(String msgId);

    /**
     * 20261017-chenweihua：改为返回 IPage，与本模块其它分页接口（如 ImTopLeftCornerController）
     * 保持一致，让前端拿到 total 做分页控件。data 结构随之由数组变为分页对象。
     */
    IPage<MessageFavoriteDTO> getFavoriteList(Integer page, Integer pageSize);

    boolean isFavorited(String msgId);
}
