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

    int insert(StudioEvent entity);

    /**
     * 乐观锁更新：WHERE id=? AND revision=?，成功则 revision+1。
     *
     * @return 影响行数；0 表示版本冲突或不存在
     */
    int updateWithRevision(StudioEvent entity);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);
}
