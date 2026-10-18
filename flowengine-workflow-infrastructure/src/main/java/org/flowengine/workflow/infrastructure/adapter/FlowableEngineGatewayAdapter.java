package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.springframework.stereotype.Component;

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
 * @author ChenWeihua
 * @since JDK 25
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

    // ==================== 20261014-A0-2 第 6 批新增（薄委托） ====================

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

    // ==================== 20261014-A0-2 第 6 批（第二批新增，薄委托） ====================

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
     * <p>这里的布尔判断是<b>类型收敛</b>：调用方原本对引擎返回的
     * {@code HistoricProcessInstance} 只做 {@code != null && getEndTime() == null}，
     * 该引擎类型不能漏进 domain，故在适配器内就地求值。
     * 判断逻辑与原调用点逐字一致，不额外捕获异常（异常照原样上抛，由调用方 try/catch）。
     */
    @Override
    public boolean isInstanceRunningInEngine(String processInstanceId) {
        var historic = flowableEngineService.getHistoricProcessInstance(processInstanceId);
        return historic != null && historic.getEndTime() == null;
    }

    /** {@inheritDoc} 单参原样转交。 */
    @Override
    public String findProcInstIdByBusinessKey(String businessKey) {
        return flowableEngineService.findProcInstIdByBusinessKey(businessKey);
    }

    // ==================== 20261014-A0-2 第 6 批 wave2 新增（薄委托） ====================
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
}
