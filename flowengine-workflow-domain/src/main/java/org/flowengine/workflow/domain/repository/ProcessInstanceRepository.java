package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import java.util.List;
import java.util.Optional;

/**
 * 流程实例仓储接口
 */
public interface ProcessInstanceRepository {

    /**
     * 保存流程实例
     */
    ProcessInstance save(ProcessInstance instance);

    /**
     * 更新流程实例
     */
    ProcessInstance update(ProcessInstance instance);

    /**
     * 根据ID查找流程实例
     */
    Optional<ProcessInstance> findById(String id);

    /**
     * 根据业务Key查找流程实例
     */
    Optional<ProcessInstance> findByBusinessKey(String businessKey);

    /**
     * 根据任务ID查找流程实例
     */
    Optional<ProcessInstance> findByTaskId(String taskId);

    /**
     * 根据发起人查询流程实例
     */
    List<ProcessInstance> findByStartUserId(String startUserId);

    /**
     * 根据流程定义Key查询流程实例
     */
    List<ProcessInstance> findByProcessDefinitionKey(String processDefinitionKey);

    /**
     * 根据流程定义Key查询单个流程实例
     */
    Optional<ProcessInstance> findByProcKey(String procKey);

    /**
     * 根据发起人和流程定义查询流程实例（用于关联流程查询）
     */
    List<ProcessInstance> findByStarterAndProcKey(String starter, String procKey, int limit);

    /**
     * 删除流程实例
     */
    void delete(String id);
}
