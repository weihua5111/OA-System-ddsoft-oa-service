package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.task.TaskQuery;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 任务仓储接口
 */
public interface TaskRepository {

    /**
     * 根据任务ID查找任务
     */
    Optional<TaskQuery> findById(String taskId);

    /**
     * 根据办理人查询任务列表
     */
    List<TaskQuery> findByAssignee(String assignee);

    /**
     * 根据办理人和参数查询任务列表
     */
    List<TaskQuery> findByAssigneeAndParams(String assignee, Map<String, Object> params);

    /**
     * 根据候选用户查询任务列表
     */
    List<TaskQuery> findByCandidateUser(String candidateUser);

    /**
     * 根据流程实例ID查询任务列表
     */
    List<TaskQuery> findByProcessInstanceId(String processInstanceId);

    /**
     * 根据流程定义Key查询任务列表
     */
    List<TaskQuery> findByProcessDefinitionKey(String processDefinitionKey);

    /**
     * 更新任务
     */
    void update(TaskQuery task);

    /**
     * 删除任务
     */
    void delete(String taskId);
}
