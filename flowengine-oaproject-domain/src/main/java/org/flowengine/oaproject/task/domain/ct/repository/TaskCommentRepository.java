package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.TaskComment;

import java.util.Collection;
import java.util.List;

/**
 * ct_comment 仓储接口（ct 重构 T0-02，应用层只依赖本接口）
 */
public interface TaskCommentRepository {

    /** 保存（id 空=新增，否则更新）；返回主键 */
    Long save(TaskComment entity);

    TaskComment findById(Long id);

    List<TaskComment> findByIds(Collection<Long> ids);

    int deleteByIds(Collection<Long> ids);

    List<TaskComment> findByTaskId(Long taskId);

    int deleteByTaskId(Long taskId);

    int incrementLike(Long id);

}
