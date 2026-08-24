package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.vo.NewtabMyAppVo;

import java.util.List;

/**
 * 我的应用Service接口
 * 20260515-陈伟华-我的应用业务逻辑层
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
public interface INewtabMyAppService {

    /**
     * 查询我的应用列表
     * 20260515-陈伟华-返回当前用户收藏的应用
     *
     * @return 我的应用列表
     */
    List<NewtabMyAppVo> listMyApps();

    /**
     * 收藏应用
     * 20260515-陈伟华-添加到我的应用
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    boolean collect(Long appId);

    /**
     * 取消收藏
     * 20260515-陈伟华-从我的应用移除
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    boolean uncollect(Long appId);

    /**
     * 检查是否已收藏
     * 20260515-陈伟华-判断应用是否在我的应用中
     *
     * @param appId 应用ID
     * @return 是否已收藏
     */
    boolean isCollected(Long appId);

    /**
     * 置顶应用
     * 20260515-陈伟华-将应用置顶显示
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    boolean setTop(Long appId);

    /**
     * 取消置顶
     * 20260515-陈伟华-取消应用置顶
     *
     * @param appId 应用ID
     * @return 是否成功
     */
    boolean cancelTop(Long appId);
}
