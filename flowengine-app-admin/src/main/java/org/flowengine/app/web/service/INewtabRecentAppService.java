package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.vo.NewtabRecentAppVo;

import java.util.List;

/**
 * 最近使用应用Service接口
 * 20260515-陈伟华-最近使用应用业务逻辑层
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
public interface INewtabRecentAppService {

    /**
     * 查询最近使用应用列表
     * 20260515-陈伟华-按最后使用时间倒序返回
     *
     * @param source 来源:pc/mobile
     * @param limit 返回数量限制
     * @return 最近使用应用列表
     */
    List<NewtabRecentAppVo> listRecent(String source, Integer limit);

    /**
     * 记录应用使用
     * 20260515-陈伟华-每次打开应用时调用，更新使用时间和次数
     *
     * @param appId 应用ID
     * @param source 来源:pc/mobile
     * @return 是否成功
     */
    boolean recordUse(Long appId, String source);

    /**
     * 清空最近使用
     * 20260515-陈伟华-清空当前用户的最近使用记录
     *
     * @param source 来源:pc/mobile
     * @return 是否成功
     */
    boolean clear(String source);
}
