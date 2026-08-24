package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.task.TaskAssignee;

import java.util.List;
import java.util.Optional;

/**
 * 任务分配仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface TaskAssigneeRepository {

    Optional<TaskAssignee> findById(String id);

    List<TaskAssignee> findByTaskId(String taskId);

    List<TaskAssignee> findByUserId(String userId);

    List<String> findTaskIdsByUserId(String userId, String workerType);

    Optional<TaskAssignee> findByTaskAndUser(String taskId, String userId);

    TaskAssignee save(TaskAssignee assignee);

    void deleteById(String id);

    int deleteAllByTaskId(String taskId);

    int deleteByTaskAndUser(String taskId, String userId);

    int batchInsert(List<TaskAssignee> assignees);

    int countByTaskAndUser(String taskId, String userId);
}
