package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.TaskDependency;

import java.util.Collection;
import java.util.List;

/**
 * ct_dependency 仓储接口（ct 重构 T0-02，应用层只依赖本接口）
 */
public interface TaskDependencyRepository {

    /** 保存（id 空=新增，否则更新）；返回主键 */
    Long save(TaskDependency entity);

    TaskDependency findById(Long id);

    List<TaskDependency> findByIds(Collection<Long> ids);

    int deleteByIds(Collection<Long> ids);

    List<TaskDependency> findByTaskId(Long taskId);

    int deleteByTaskId(Long taskId);

    List<TaskDependency> findByTargetId(Long targetTaskId);

    /** 批量查多个任务的前置依赖（甘特 CPM 用，防 N+1） */
    List<TaskDependency> findByTaskIds(java.util.Collection<Long> taskIds);

}
