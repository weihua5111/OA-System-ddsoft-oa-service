package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.ChecklistItem;

import java.util.Collection;
import java.util.List;

/**
 * ct_checklist 仓储接口（ct 重构 T0-02，应用层只依赖本接口）
 */
public interface ChecklistItemRepository {

    /** 保存（id 空=新增，否则更新）；返回主键 */
    Long save(ChecklistItem entity);

    ChecklistItem findById(Long id);

    List<ChecklistItem> findByIds(Collection<Long> ids);

    int deleteByIds(Collection<Long> ids);

    List<ChecklistItem> findByTaskId(Long taskId);

    int deleteByTaskId(Long taskId);

}
