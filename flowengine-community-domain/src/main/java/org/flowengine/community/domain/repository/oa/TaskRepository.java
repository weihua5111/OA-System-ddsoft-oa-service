package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.task.TaskAggregate;

import java.util.List;
import java.util.Optional;

/**
 * 任务仓储接口
 */
public interface TaskRepository {

    Optional<TaskAggregate> findById(String id);

    List<TaskAggregate> findList(String keyword, Integer status, Integer priority,
                                 String joinType, List<String> searchUsers,
                                 String nodeId, String projectId, String userId,
                                 int pageNo, int pageSize);

    TaskAggregate save(TaskAggregate task);

    void deleteById(String id);

    void updateStatus(String id, Integer status);

    String generateSerialNo();
}
