package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioViewSession;

/**
 * Studio 视口会话仓储（文档 35 §3.2.3）
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
public interface StudioViewSessionRepository {

    /** 当前用户在某项目某页的视口；不存在返回 null */
    StudioViewSession selectByUserProjectPage(Long userId, Long projectId, Long pageId);

    /**
     * 幂等写入：已存在则覆盖 x/y/zoom，否则新增。
     * 视图移动/缩放任一动作落盘时调用，避免重复记账。
     *
     * @return 影响行数
     */
    int upsert(StudioViewSession entity);
}