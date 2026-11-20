package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.TaskMember;

import java.util.Collection;
import java.util.List;

/**
 * ct_member 仓储接口（ct 重构 T0-02，应用层只依赖本接口）
 */
public interface TaskMemberRepository {

    /** 保存（id 空=新增，否则更新）；返回主键 */
    Long save(TaskMember entity);

    TaskMember findById(Long id);

    List<TaskMember> findByIds(Collection<Long> ids);

    int deleteByIds(Collection<Long> ids);

    List<TaskMember> findByTaskId(Long taskId);

    int deleteByTaskId(Long taskId);

    List<TaskMember> findByTaskIds(Collection<Long> taskIds);

    List<Long> findTaskIdsByUser(Long userId, Collection<String> roles);

    int removeByTaskIdAndUser(Long taskId, Long userId);

}
