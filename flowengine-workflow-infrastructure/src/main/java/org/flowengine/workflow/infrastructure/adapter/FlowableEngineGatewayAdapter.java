package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * {@link FlowableEngineGateway} 的 infrastructure 实现（薄委托）。
 *
 * <p>把领域端口转接到 {@link FlowableEngineService}。本类<b>刻意不加 {@code @Primary}</b>：
 * 本仓同类适配器（{@code ProcessDefinitionRepositoryAdapter} 等）一律不加，
 * 按接口类型注入即可被 Spring 唯一匹配；加了只会造成主 bean 争夺。
 *
 * <p><b>薄委托是本类的第一约束</b>，具体指三件事：
 * <ol>
 *   <li><b>不加加工</b>：不判空、不 trim、不兜底替换、不加日志分支、不加自己的事务边界；</li>
 *   <li><b>不吞异常</b>：引擎抛什么就往上抛什么，让 application 层决定如何翻译；</li>
 *   <li><b>不改返回值语义</b>：{@code deployProcess} 唯一的加工是
 *       {@code Deployment → String deploymentId} 这一层<b>类型收敛</b>——引擎返回的是
 *       {@code org.flowable.engine.repository.Deployment}，那是 Flowable 的类型，
 *       不能漏进 domain（domain 模块根本没有 flowable 依赖）。
 *       而两个调用方（{@code ModelDesignApplicationService#deploy}）本来就只用 {@code getId()}，
 *       因此这层收敛不丢任何信息。</li>
 * </ol>
 *
 */
@Component
@RequiredArgsConstructor
public class FlowableEngineGatewayAdapter implements FlowableEngineGateway {

    private final FlowableEngineService flowableEngineService;

    /**
     * {@inheritDoc}
     * <p>四个参数原样转交，{@code modelVersion} 即便为 {@code null} 也不做任何兜底替换
     * （引擎侧本就忽略该参数，这里保持调用契约逐字不变）。
     */
    @Override
    public String deployProcess(String processKey, String processName, String bpmnXml, Integer modelVersion) {
        return flowableEngineService.deployProcess(processKey, processName, bpmnXml, modelVersion).getId();
    }

    /**
     * {@inheritDoc}
     * <p>Key 原样转交，包括 {@code null} / 空白串——幂等判断留在引擎侧，适配器不抢这个决策。
     */
    @Override
    public void undeployProcess(String processDefinitionKey) {
        flowableEngineService.deleteProcessDefinitionByKey(processDefinitionKey);
    }

    // ====================  第 6 批新增（薄委托） ====================

    /**
     * {@inheritDoc}
     * <p>三参原样转交；引擎返回的 {@code org.flowable.engine.runtime.ProcessInstance}
     * 在此丢弃——调用方（FreeFlowApplicationService）不消费返回值，端口已声明为 void。
     */
    @Override
    public void startProcessInstance(String processDefinitionKey, String businessKey, Map<String, Object> variables) {
        flowableEngineService.startProcessInstance(processDefinitionKey, businessKey, variables);
    }

    /** {@inheritDoc} 两参原样转交。 */
    @Override
    public void completeTask(String taskId, Map<String, Object> variables) {
        flowableEngineService.completeTask(taskId, variables);
    }

    /** {@inheritDoc} 两参原样转交。 */
    @Override
    public void deleteProcessInstance(String processInstanceId, String deleteReason) {
        flowableEngineService.deleteProcessInstance(processInstanceId, deleteReason);
    }

    /** {@inheritDoc} 原样转交，返回值不做加工。 */
    @Override
    public List<Map<String, Object>> getHistoricTaskTimeline(String processInstanceId) {
        return flowableEngineService.getHistoricTaskTimeline(processInstanceId);
    }

    /** {@inheritDoc} 原样转交，返回值不做加工。 */
    @Override
    public List<Map<String, Object>> getRunningTaskTimeline(String processInstanceId) {
        return flowableEngineService.getRunningTaskTimeline(processInstanceId);
    }

    /** {@inheritDoc} 原样转交，返回值不做加工。 */
    @Override
    public List<String> getHandledInstanceIds(String userId) {
        return flowableEngineService.getHandledInstanceIds(userId);
    }

    /** {@inheritDoc} 单参/双参原样转交。 */
    @Override
    public boolean hasTaskForUser(String instId, String userId) {
        return flowableEngineService.hasTaskForUser(instId, userId);
    }

    /** {@inheritDoc} 原样转交，返回值不做加工。 */
    @Override
    public String generateInstId() {
        return flowableEngineService.generateInstId();
    }

    /** {@inheritDoc} 三参原样转交。 */
    @Override
    public boolean setVariable(String executionId, String variableName, Object value) {
        return flowableEngineService.setVariable(executionId, variableName, value);
    }

    /** {@inheritDoc} 原样转交，返回值不做加工。 */
    @Override
    public Map<String, Object> getVariables(String executionId) {
        return flowableEngineService.getVariables(executionId);
    }

    // ====================  第 6 批（第二批新增，薄委托） ====================

    /** {@inheritDoc} 单参原样转交。 */
    @Override
    public void suspendProcessInstance(String processInstanceId) {
        flowableEngineService.suspendProcessInstance(processInstanceId);
    }

    /** {@inheritDoc} 单参原样转交。 */
    @Override
    public void activateProcessInstance(String processInstanceId) {
        flowableEngineService.activateProcessInstance(processInstanceId);
    }

    /** {@inheritDoc} 两参原样转交。 */
    @Override
    public void stopProcessInstance(String processInstanceId, String reason) {
        flowableEngineService.stopProcessInstance(processInstanceId, reason);
    }

    /**
     * {@inheritDoc}
     *
     * <p>20261130-chenweihua：原实现查历史表并按 {@code endTime == null} 判定，
     * 而 {@code getHistoricProcessInstance} 内部把异常吞成 null，任何查询故障都会被
     * 误判成「实例已结束」，终止/删除链路因此静默跳过引擎动作。改查运行时表，
     * 只回答「引擎里是否还活着」这一个问题，异常原样上抛由调用方处理。</p>
     */
    @Override
    public boolean isInstanceRunningInEngine(String processInstanceId) {
        return flowableEngineService.isProcessInstanceRunning(processInstanceId);
    }

    /** {@inheritDoc} 单参原样转交。 */
    @Override
    public String findProcInstIdByBusinessKey(String businessKey) {
        return flowableEngineService.findProcInstIdByBusinessKey(businessKey);
    }

    // ====================  第 6 批 第二轮 新增（薄委托） ====================
    // 背景：ProcessInstanceStatisticsService / ProcessInstanceDisplayService 此前直接注入
    // FlowableEngineService，按绞杀者范式把其真正调用的 6 个动作提升为端口方法。

    /** {@inheritDoc} 单参原样转交。 */
    @Override
    public long countTasksByAssignee(String userId) {
        return flowableEngineService.countTasksByAssignee(userId);
    }

    /** {@inheritDoc} 单参原样转交。 */
    @Override
    public long countHistoricTasksByAssignee(String userId) {
        return flowableEngineService.countHistoricTasksByAssignee(userId);
    }

    /** {@inheritDoc} 单参原样转交。 */
    @Override
    public long countRunningInstancesByStarter(String userId) {
        return flowableEngineService.countRunningInstancesByStarter(userId);
    }

    /** {@inheritDoc} 单参原样转交。 */
    @Override
    public long countCompletedInstancesByStarter(String userId) {
        return flowableEngineService.countCompletedInstancesByStarter(userId);
    }

    /** {@inheritDoc} 单参原样转交。 */
    @Override
    public long countHistoricProcessInstancesByStarter(String userId) {
        return flowableEngineService.countHistoricProcessInstancesByStarter(userId);
    }

    /** {@inheritDoc} 原样转交，返回值不做加工。 */
    @Override
    public String getProcessTraceSvg(String processInstanceId) {
        return flowableEngineService.getProcessTraceSvg(processInstanceId);
    }

    /** {@inheritDoc} 两参原样转交。 */
    @Override
    public long countTasksByAssigneeAndProcKey(String userId, String procKey) {
        return flowableEngineService.countTasksByAssigneeAndProcKey(userId, procKey);
    }

    // ====================  AD-002 第一批新增（薄委托） ====================

    /** {@inheritDoc} 四参原样转交，signType 即便引擎忽略也不做兜底替换。 */
    @Override
    public void addSign(String instId, String stepId, String targetUserId, String signType) {
        flowableEngineService.addSign(instId, stepId, targetUserId, signType);
    }

    /** {@inheritDoc} 三参原样转交，参数语义与引擎侧一致，适配器不做任何折算。 */
    @Override
    public void removeSign(String instId, String stepId, String targetUserId) {
        flowableEngineService.removeSign(instId, stepId, targetUserId);
    }

    /** {@inheritDoc} 两参原样转交，返回值不做加工。 */
    @Override
    public List<String> getSignUsers(String instId, String stepId) {
        return flowableEngineService.getSignUsers(instId, stepId);
    }

    /** {@inheritDoc} 两参原样转交，返回值不做加工。 */
    @Override
    public Map<String, Object> getSignProgress(String instId, String stepId) {
        return flowableEngineService.getSignProgress(instId, stepId);
    }

    /** {@inheritDoc} 两参原样转交。 */
    @Override
    public void addCandidateUser(String taskId, String userId) {
        flowableEngineService.addCandidateUser(taskId, userId);
    }

    /**
     * {@inheritDoc}
     * <p>唯一的加工是 {@code Task → String assignee} 这一层<b>类型收敛</b>：
     * 引擎返回的 {@code org.flowable.task.api.Task} 是 Flowable 类型，不能漏进 domain，
     * 而调用方（TaskSignService）本来就只读 {@code getAssignee()}，收敛不丢信息。
     * 任务不存在返回 null；引擎异常不吞，原样上抛由调用方 catch。
     */
    @Override
    public String findTaskAssignee(String taskId) {
        org.flowable.task.api.Task task = flowableEngineService.getTaskById(taskId);
        return task != null ? task.getAssignee() : null;
    }

    // ====================  AD-002 第二批新增（薄委托） ====================

    /**
     * {@inheritDoc}
     * <p>唯一的加工是 {@code Task → EngineTask} 这一层<b>类型收敛</b>：
     * 调用方消费 getId / getTaskDefinitionKey / getAssignee 三个值，逐字段平移，
     * 任务不存在返回 null（与迁移前 {@code Task == null} 判断逐字等价）。
     */
    @Override
    public EngineTask findTaskById(String taskId) {
        return toEngineTask(flowableEngineService.getTaskById(taskId));
    }

    /**
     * {@inheritDoc}
     * <p>20261212-chenweihua：AD-002 第三批。{@code HistoricTaskInstance → EngineTask}
     * 三字段类型收敛，与 {@link #findTaskById} 同口径。引擎服务 getHistoricTaskById
     * 内部已对查询异常记 warn 并返回 null，本适配器不再叠加 try-catch（薄委托）。
     */
    @Override
    public EngineTask findHistoricTaskById(String taskId) {
        org.flowable.task.api.history.HistoricTaskInstance ht = flowableEngineService.getHistoricTaskById(taskId);
        if (ht == null) {
            return null;
        }
        return new EngineTask(ht.getId(), ht.getTaskDefinitionKey(), ht.getAssignee(), ht.getName(), ht.getProcessInstanceId(), ht.getProcessDefinitionId());
    }

    /**
     * {@inheritDoc}
     * <p>逐元素 {@code Task → EngineTask} 类型收敛，排序由引擎侧承载；
     * 引擎返回 null 时原样返回 null（薄委托，不做兜底替换）。
     */
    @Override
    public List<EngineTask> listActiveTasksByInstanceId(String processInstanceId) {
        List<org.flowable.task.api.Task> tasks = flowableEngineService.listActiveTasksByInstanceId(processInstanceId);
        if (tasks == null) {
            return null;
        }
        return tasks.stream().map(FlowableEngineGatewayAdapter::toEngineTask)
                .collect(java.util.stream.Collectors.toList());
    }

    /** {@inheritDoc} 两参原样转交，返回值不做加工。 */
    @Override
    public boolean redirectToStep(String procInstId, String targetStepId) {
        return flowableEngineService.redirectToStep(procInstId, targetStepId);
    }

    /** {@inheritDoc} 两参原样转交。 */
    @Override
    public void rejectToPreviousStep(String taskId, String reason) {
        flowableEngineService.rejectToPreviousStep(taskId, reason);
    }

    /** {@inheritDoc} 三参原样转交，参数顺序与引擎签名逐字一致，适配器不做任何折算。 */
    @Override
    public void rejectTask(String taskId, String reason, String targetStepId) {
        flowableEngineService.rejectTask(taskId, reason, targetStepId);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public List<Map<String, Object>> getRejectableSteps(String taskId) {
        return flowableEngineService.getRejectableSteps(taskId);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public Map<String, Object> getPreviousSourceStep(String taskId) {
        return flowableEngineService.getPreviousSourceStep(taskId);
    }

    /** {@inheritDoc} 三参原样转交。 */
    @Override
    public void withdrawProcess(String instId, String userId, String opinion) {
        flowableEngineService.withdrawProcess(instId, userId, opinion);
    }

    /** {@inheritDoc} 两参原样转交。 */
    @Override
    public void claimTask(String taskId, String userId) {
        flowableEngineService.claimTask(taskId, userId);
    }

    /** {@inheritDoc} 单参原样转交。 */
    @Override
    public void unclaimTask(String taskId) {
        flowableEngineService.unclaimTask(taskId);
    }

    /** {@inheritDoc} 两参原样转交。 */
    @Override
    public void removeCandidateUser(String taskId, String userId) {
        flowableEngineService.removeCandidateUser(taskId, userId);
    }

    /** {@inheritDoc} 两参原样转交。 */
    @Override
    public void transferTask(String taskId, String targetUserId) {
        flowableEngineService.transferTask(taskId, targetUserId);
    }

    /** {@inheritDoc} 两参原样转交。 */
    @Override
    public void delegateTask(String taskId, String targetUserId) {
        flowableEngineService.delegateTask(taskId, targetUserId);
    }

    /** Task → 领域投影（逐字段，任务不存在返回 null）。 */
    private static EngineTask toEngineTask(org.flowable.task.api.Task task) {
        if (task == null) {
            return null;
        }
        return new EngineTask(task.getId(), task.getTaskDefinitionKey(), task.getAssignee(), task.getName(), task.getProcessInstanceId(), task.getProcessDefinitionId());
    }

    // ==================== AD-002 第五批新增（TaskQueryService / ProcessDefinitionApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public Map<String, Object> getTaskVariables(String taskId) {
        return flowableEngineService.getTaskVariables(taskId);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工（含引擎服务内部兜底口径）。 */
    @Override
    public Map<String, String> getDeploymentCategoryBatch(Collection<String> deploymentIds) {
        return flowableEngineService.getDeploymentCategoryBatch(deploymentIds);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工（含引擎服务内部兜底口径）。 */
    @Override
    public Map<String, Long> getDeploymentTimeBatch(Collection<String> deploymentIds) {
        return flowableEngineService.getDeploymentTimeBatch(deploymentIds);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public String getDeploymentCategory(String deploymentId) {
        return flowableEngineService.getDeploymentCategory(deploymentId);
    }

    // ==================== AD-002 第六批新增（SubmitPostProcess/StartStep/ProcessInfo 注入端口化，薄委托） ====================

    /**
     * {@inheritDoc}
     * <p>20261212-chenweihua：引擎服务 getHistoricProcessInstance 内部已对查询异常
     * 吞掉并返回 null，本适配器不再叠加 try-catch；历史实例只消费 endTime，最小投影收敛。
     */
    @Override
    public org.flowengine.workflow.domain.model.instance.EngineHistoricProcessInstance findHistoricProcessInstance(String processInstanceId) {
        org.flowable.engine.history.HistoricProcessInstance hpi =
                flowableEngineService.getHistoricProcessInstance(processInstanceId);
        if (hpi == null) {
            return null;
        }
        return new org.flowengine.workflow.domain.model.instance.EngineHistoricProcessInstance(
                toLocalDateTime(hpi.getEndTime()));
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public long countHistoricProcessInstances(String processDefinitionKey) {
        return flowableEngineService.countHistoricProcessInstances(processDefinitionKey);
    }

    /**
     * {@inheritDoc}
     * <p>逐元素类型收敛，排序由引擎侧承载；引擎返回 null 时原样返回 null（薄委托）。
     */
    @Override
    public List<org.flowengine.workflow.domain.model.instance.EngineHistoricActivity> listAllHistoricActivities(String processInstanceId) {
        List<org.flowable.engine.history.HistoricActivityInstance> activities =
                flowableEngineService.listAllHistoricActivities(processInstanceId);
        if (activities == null) {
            return null;
        }
        return activities.stream()
                .map(a -> new org.flowengine.workflow.domain.model.instance.EngineHistoricActivity(
                        a.getActivityId(), a.getActivityType(), a.getActivityName(),
                        toLocalDateTime(a.getStartTime()), toLocalDateTime(a.getEndTime())))
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * {@inheritDoc}
     * <p>逐元素类型收敛，排序由引擎侧承载；引擎返回 null 时原样返回 null（薄委托）。
     */
    @Override
    public List<org.flowengine.workflow.domain.model.task.EngineHistoricTask> listHistoricTasks(String processInstanceId) {
        List<org.flowable.task.api.history.HistoricTaskInstance> tasks =
                flowableEngineService.listHistoricTasks(processInstanceId);
        if (tasks == null) {
            return null;
        }
        return tasks.stream()
                .map(t -> new org.flowengine.workflow.domain.model.task.EngineHistoricTask(
                        t.getTaskDefinitionKey(), t.getAssignee(),
                        toLocalDateTime(t.getStartTime()), toLocalDateTime(t.getEndTime())))
                .collect(java.util.stream.Collectors.toList());
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public List<String> getRunningActiveActivities(String processInstanceId) {
        return flowableEngineService.getRunningActiveActivities(processInstanceId);
    }

    /** {@inheritDoc} 单参原样转交，异常不吞（调用方自带 try/catch 兜底）。 */
    @Override
    public boolean isProcessFinished(String processInstanceId) {
        return flowableEngineService.isProcessFinished(processInstanceId);
    }

    /**
     * Date 转 LocalDateTime——与迁移前 ProcessInfoApplicationService 私有
     * toLocalDateTime 逐字同一口径（系统默认时区，null 原样保留）。
     */
    private static java.time.LocalDateTime toLocalDateTime(java.util.Date d) {
        if (d == null) {
            return null;
        }
        return java.time.LocalDateTime.ofInstant(d.toInstant(), java.time.ZoneId.systemDefault());
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，查不到返回 null，不做兜底替换。 */
    @Override
    public String findInstIdByProcInstId(String procInstId) {
        return flowableEngineService.findInstIdByProcInstId(procInstId);
    }

    /**
     * {@inheritDoc}
     * <p>唯一的加工是 {@code ProcessDefinition → EngineProcessDefinition} 这一层类型收敛：
     * 调用方（TaskNextStepService procKey 补齐分支）只消费 getKey() 与存在性，
     * 定义不存在返回 null，引擎异常不吞原样上抛。
     */
    @Override
    public org.flowengine.workflow.domain.model.definition.EngineProcessDefinition findProcessDefinition(String processDefinitionId) {
        org.flowable.engine.repository.ProcessDefinition pd =
                flowableEngineService.getProcessDefinition(processDefinitionId);
        return pd == null ? null
                : new org.flowengine.workflow.domain.model.definition.EngineProcessDefinition(pd.getKey());
    }

    /** {@inheritDoc} 两参原样转交，返回值不做加工。 */
    @Override
    public List<Map<String, Object>> getNextStepInfosByTaskId(String taskId, Map<String, Object> variables) {
        return flowableEngineService.getNextStepInfosByTaskId(taskId, variables);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public List<Map<String, Object>> getAllUserTasksByTaskId(String taskId) {
        return flowableEngineService.getAllUserTasksByTaskId(taskId);
    }

    /** {@inheritDoc} 两参原样转交，返回值不做加工。 */
    @Override
    public Map<String, List<String>> getCandidateUsersBatch(Collection<String> stepIds, String procKey) {
        return flowableEngineService.getCandidateUsersBatch(stepIds, procKey);
    }

    /** {@inheritDoc} 单参原样转交，异常不吞（彻底删除事务由调用方承载）。 */
    @Override
    public void cleanHistoricDataByDeploymentId(String deploymentId) {
        flowableEngineService.cleanHistoricDataByDeploymentId(deploymentId);
    }

    /** {@inheritDoc} 单参原样转交，异常不吞。 */
    @Override
    public void deleteDeployment(String deploymentId) {
        flowableEngineService.deleteDeployment(deploymentId);
    }

    // ==================== wfapi1 新增（M3 workflow api 层瘦身，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，返回值不做加工（键集由引擎侧承载）。 */
    @Override
    public List<Map<String, Object>> getPendingTasksByInstanceId(String processInstanceId) {
        return flowableEngineService.getPendingTasksByInstanceId(processInstanceId);
    }

    // ==================== AD-002 第十批新增（Urge/ProcessTask 注入端口化，薄委托） ====================

    /** {@inheritDoc} 两参原样转交，返回值不做加工（键集由引擎侧承载）。 */
    @Override
    public List<Map<String, Object>> getPendingTasksByInstanceAndUser(String processInstanceId, String userId) {
        return flowableEngineService.getPendingTasksByInstanceAndUser(processInstanceId, userId);
    }

    /** {@inheritDoc} 两参原样转交，异常不吞（任务不存在文案由引擎侧承载）。 */
    @Override
    public void backTask(String taskId, String reason) {
        flowableEngineService.backTask(taskId, reason);
    }

    /** {@inheritDoc} 三参原样转交，异常不吞（任务不存在/目标用户为空文案由引擎侧承载）。 */
    @Override
    public void forwardTask(String taskId, String targetUserId, String opinion) {
        flowableEngineService.forwardTask(taskId, targetUserId, opinion);
    }

    /**
     * {@inheritDoc}
     * <p>逐元素 {@code HistoricActivityInstance → EngineHistoricActivity} 类型收敛
     * （与 {@link #listAllHistoricActivities} 同口径），过滤（userTask + finished）
     * 与排序（结束时间倒序）由引擎侧承载，适配器不重排；
     * 引擎返回 null 时原样返回 null（薄委托，不做兜底替换）。
     */
    @Override
    public List<org.flowengine.workflow.domain.model.instance.EngineHistoricActivity> getHistoricActiveActivities(String processInstanceId) {
        List<org.flowable.engine.history.HistoricActivityInstance> activities =
                flowableEngineService.getHistoricActiveActivities(processInstanceId);
        if (activities == null) {
            return null;
        }
        return activities.stream()
                .map(a -> new org.flowengine.workflow.domain.model.instance.EngineHistoricActivity(
                        a.getActivityId(), a.getActivityType(), a.getActivityName(),
                        toLocalDateTime(a.getStartTime()), toLocalDateTime(a.getEndTime())))
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * {@inheritDoc}
     * <p>唯一的加工是 {@code ProcessDefinition → deploymentId} 这一层类型收敛：
     * 调用方（ModelIdResolver 兜底路径）只消费 getDeploymentId() 与存在性，
     * 定义不存在返回 null，引擎异常不吞原样上抛。
     */
    @Override
    public String findDeploymentIdByProcessDefinitionId(String processDefinitionId) {
        org.flowable.engine.repository.ProcessDefinition pd =
                flowableEngineService.getProcessDefinition(processDefinitionId);
        return pd == null ? null : pd.getDeploymentId();
    }

    // ==================== AD-002 第九批新增（ExternalUse/FlowableModelEditor 注入端口化，薄委托） ====================

    /**
     * {@inheritDoc}
     * <p>三参原样转交；唯一的加工是 {@code ProcessInstance → EngineProcessInstance}
     * 这一层类型收敛：调用方（ExternalUseService.doStart）只消费 getId() 与
     * 对象存在性，引擎返回 null 时投影为 null，引擎异常不吞原样上抛。
     */
    @Override
    public org.flowengine.workflow.domain.model.instance.EngineProcessInstance startProcessInstanceWithResult(
            String processDefinitionKey, String businessKey, Map<String, Object> variables) {
        org.flowable.engine.runtime.ProcessInstance pi =
                flowableEngineService.startProcessInstance(processDefinitionKey, businessKey, variables);
        return pi == null ? null
                : new org.flowengine.workflow.domain.model.instance.EngineProcessInstance(pi.getId());
    }

    /**
     * {@inheritDoc}
     * <p>五参原样转交；唯一的加工是 {@code Deployment → String deploymentId}
     * 这一层类型收敛（与 deployProcess 同口径），调用方只消费 getId()。
     */
    @Override
    public String deployEditorResource(String deploymentName, String deploymentKey, String category,
                                       String resourceName, String bpmnXml) {
        return flowableEngineService.deployEditorResource(
                deploymentName, deploymentKey, category, resourceName, bpmnXml).getId();
    }

    /**
     * {@inheritDoc}
     * <p>唯一的加工是 {@code ProcessDefinition → EngineDeployedDefinition} 这一层
     * 类型收敛：调用方（FlowableModelEditorService.syncVersionAfterDeploy）只消费
     * getKey()/getVersion() 与存在性，查不到返回 null，引擎异常不吞原样上抛。
     */
    @Override
    public org.flowengine.workflow.domain.model.definition.EngineDeployedDefinition findLatestDefinitionByDeploymentId(
            String deploymentId) {
        org.flowable.engine.repository.ProcessDefinition pd =
                flowableEngineService.getLatestProcessDefinitionByDeploymentId(deploymentId);
        return pd == null ? null
                : new org.flowengine.workflow.domain.model.definition.EngineDeployedDefinition(
                        pd.getKey(), pd.getVersion());
    }
}
