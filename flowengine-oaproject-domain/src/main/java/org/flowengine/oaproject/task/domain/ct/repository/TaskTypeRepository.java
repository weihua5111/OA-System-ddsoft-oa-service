package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.TaskType;

import java.util.Collection;
import java.util.List;

/**
 * ct_type 仓储接口（ct 重构 T0-02，应用层只依赖本接口）
 */
public interface TaskTypeRepository {

    /** 保存（id 空=新增，否则更新）；返回主键 */
    Long save(TaskType entity);

    TaskType findById(Long id);

    List<TaskType> findByIds(Collection<Long> ids);

    int deleteByIds(Collection<Long> ids);

    TaskType findByCode(String code);

}
