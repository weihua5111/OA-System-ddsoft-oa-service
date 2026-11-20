package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.TaskActivity;

import java.util.Collection;
import java.util.List;

/**
 * ct_activity 仓储接口（ct 重构 T0-02，应用层只依赖本接口）
 */
public interface TaskActivityRepository {

    /** 保存（id 空=新增，否则更新）；返回主键 */
    Long save(TaskActivity entity);

    TaskActivity findById(Long id);

    List<TaskActivity> findByIds(Collection<Long> ids);

    int deleteByIds(Collection<Long> ids);

    List<TaskActivity> findByTaskId(Long taskId);

    int deleteByTaskId(Long taskId);

}
