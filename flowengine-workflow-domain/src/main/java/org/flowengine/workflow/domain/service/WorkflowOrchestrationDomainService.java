package org.flowengine.workflow.domain.service;

import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.model.instance.ProcessInstanceFactory;
import org.flowengine.workflow.domain.model.definition.ProcessDefinition;
import org.flowengine.workflow.domain.model.task.TaskAction;
import org.flowengine.workflow.domain.model.task.TaskQuery;
import org.flowengine.workflow.domain.repository.ProcessDefinitionRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.repository.TaskRepository;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 流程编排领域服务 - 负责流程相关的复杂业务逻辑编排
 */
@Slf4j
public class WorkflowOrchestrationDomainService {

    private final ProcessDefinitionRepository processDefinitionRepository;
    private final ProcessInstanceRepository processInstanceRepository;
    private final TaskRepository taskRepository;

    public WorkflowOrchestrationDomainService(ProcessDefinitionRepository processDefinitionRepository,
                                               ProcessInstanceRepository processInstanceRepository,
                                               TaskRepository taskRepository) {
        this.processDefinitionRepository = processDefinitionRepository;
        this.processInstanceRepository = processInstanceRepository;
        this.taskRepository = taskRepository;
    }

    /**
     * 启动流程实例
     */
    public ProcessInstance startProcess(String processKey, String businessKey,
                                        Map<String, Object> variables, String startUserId) {
        log.info("启动流程: processKey={}, businessKey={}, startUserId={}",
                processKey, businessKey, startUserId);
        ProcessDefinition definition = processDefinitionRepository.findByKey(processKey)
                .orElseThrow(() -> new WorkflowBusinessException("流程定义不存在: " + processKey));
        if (!definition.isActive()) {
            throw new WorkflowBusinessException("流程定义未激活: " + processKey);
        }
        ProcessInstance instance = ProcessInstanceFactory.create(
                definition, businessKey, variables, startUserId);
        return processInstanceRepository.save(instance);
    }

    /**
     * 执行任务
     */
    public void executeTask(String taskId, TaskAction action) {
        log.info("执行任务: taskId={}, action={}", taskId, action.getActionType());
        Optional<ProcessInstance> instanceOpt = processInstanceRepository.findByTaskId(taskId);
        if (instanceOpt.isEmpty()) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }
        ProcessInstance instance = instanceOpt.get();
        instance.validateTaskAction(taskId, action);
        instance.executeTask(taskId, action);
        processInstanceRepository.update(instance);
    }

    /**
     * 查询任务列表
     */
    public List<TaskQuery> queryTasks(String userId, Map<String, Object> params) {
        return taskRepository.findByAssigneeAndParams(userId, params);
    }

    /**
     * 获取流程实例详情
     */
    public ProcessInstance getInstanceDetail(String processInstanceId) {
        return processInstanceRepository.findById(processInstanceId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在: " + processInstanceId));
    }

    /**
     * 取消流程实例
     */
    public void cancelInstance(String processInstanceId, String cancelReason, String userId) {
        ProcessInstance instance = getInstanceDetail(processInstanceId);
        instance.cancel(cancelReason, userId);
        processInstanceRepository.update(instance);
    }

    /**
     * 委托流程实例
     */
    public void delegateInstance(String processInstanceId, String targetUserId, String userId) {
        ProcessInstance instance = getInstanceDetail(processInstanceId);
        instance.delegate(targetUserId, userId);
        processInstanceRepository.update(instance);
    }

    /**
     * 转办流程实例
     */
    public void transferInstance(String processInstanceId, String targetUserId, String userId) {
        ProcessInstance instance = getInstanceDetail(processInstanceId);
        instance.transfer(targetUserId, userId);
        processInstanceRepository.update(instance);
    }
}
