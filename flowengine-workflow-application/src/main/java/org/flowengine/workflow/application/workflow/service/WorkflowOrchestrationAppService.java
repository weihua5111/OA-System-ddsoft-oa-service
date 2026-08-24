package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.model.task.TaskAction;
import org.flowengine.workflow.domain.model.task.TaskQuery;
import org.flowengine.workflow.domain.service.WorkflowOrchestrationDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 流程编排应用服务
 * 负责流程相关的复制粘贴业务逻辑编排，包括事件管理 *
 * @author ChenWeihua
 */
@Service
@RequiredArgsConstructor
public class WorkflowOrchestrationAppService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowOrchestrationAppService.class);

    private final WorkflowOrchestrationDomainService domainService;

    /**
     * 启动流程实例
     */
    @Transactional(rollbackFor = Exception.class)
    public ProcessInstance startProcess(String processKey, String businessKey,
                                        Map<String, Object> variables, String startUserId) {
        return domainService.startProcess(processKey, businessKey, variables, startUserId);
    }

    /**
     * 执行任务
     */
    @Transactional(rollbackFor = Exception.class)
    public void executeTask(String taskId, TaskAction action) {
        domainService.executeTask(taskId, action);
    }

    /**
     * 查询任务列表
     */
    public List<TaskQuery> queryTasks(String userId, Map<String, Object> params) {
        return domainService.queryTasks(userId, params);
    }

    /**
     * 获取流程实例详情
     */
    public ProcessInstance getInstanceDetail(String processInstanceId) {
        return domainService.getInstanceDetail(processInstanceId);
    }

    /**
     * 取消流程实例
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelInstance(String processInstanceId, String cancelReason, String userId) {
        domainService.cancelInstance(processInstanceId, cancelReason, userId);
    }

    /**
     * 委托流程实例
     */
    @Transactional(rollbackFor = Exception.class)
    public void delegateInstance(String processInstanceId, String targetUserId, String userId) {
        domainService.delegateInstance(processInstanceId, targetUserId, userId);
    }

    /**
     * 转办流程实例
     */
    @Transactional(rollbackFor = Exception.class)
    public void transferInstance(String processInstanceId, String targetUserId, String userId) {
        domainService.transferInstance(processInstanceId, targetUserId, userId);
    }
}
