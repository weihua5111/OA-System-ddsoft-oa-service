package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.vo.NewtabMyAppVo;

import java.util.List;

/**
 * 我的应用Service接口
 * 我的应用业务逻辑层
 *
 */
public interface INewtabMyAppService {

    /**
     * 查询我的应用列表
     * 返回当前用户收藏的应用
     *
     * @return 我的应用列表
     */
    List<NewtabMyAppVo> listMyApps();

    /**
     * 收藏应用
     * 添加到我的应用
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    boolean collect(Long appId);

    /**
     * 取消收藏
     * 从我的应用移除
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    boolean uncollect(Long appId);

    /**
     * 检查是否已收藏
     * 判断应用是否在我的应用中
     *
     * @param appId 应用ID
     * @return 是否已收藏
     */
    boolean isCollected(Long appId);

    /**
     * 置顶应用
     * 将应用置顶显示
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    boolean setTop(Long appId);

    /**
     * 取消置顶
     * 取消应用置顶
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    boolean cancelTop(Long appId);
}
