package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioEvent;

import java.util.List;

/**
 * Studio 事件仓储（文档 34 §11.4）
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
 */
public interface StudioEventRepository {

    /** 按页拿全（含组件事件），按 sort_no 升序 */
    List<StudioEvent> selectByPageId(Long pageId);

    /** 按页 + 节点拿全（页面事件传 nodeId=""） */
    List<StudioEvent> selectByPageAndNode(Long pageId, String nodeId);

    StudioEvent selectById(Long id);

    /** 按 id 批量查（未删），供 batch 归属校验一次拉齐。20260923-chenweihua */
    List<StudioEvent> selectByIds(List<Long> ids);

    int insert(StudioEvent entity);

    /**
     * 乐观锁更新：WHERE id=? AND revision=?，成功则 revision+1。
     *
     * @return 影响行数；0 表示版本冲突或不存在
     */
    int updateWithRevision(StudioEvent entity);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 按页批量逻辑删除（页进回收站 / purge / 硬删时级联）。20260923-chenweihua */
    int deleteByPageIds(List<Long> pageIds);

    /** 页从回收站恢复时，把同页事件一并恢复。20260923-chenweihua */
    int restoreByPageIds(List<Long> pageIds);

    /** 项目删除时级联。20260923-chenweihua */
    int deleteByProjectId(Long projectId);
}
