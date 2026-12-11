package org.flowengine.workflow.infrastructure.adapter;

import org.flowable.engine.repository.Deployment;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FlowableEngineGatewayAdapter} 的委托契约测试。
 *
 * <p><b>为什么必须有这一层测试</b>：application 层测试把端口 mock 掉了，过不到实现；
 * 而「薄委托」这条硬约束的真正载体就是这个适配器 —— 它一旦开始自作主张
 * （吞异常、自己判空、传错参数顺序、偷偷加日志分支），application 层的测试<b>一条都不会红</b>，
 * 因为它们 mock 的是端口而不是适配器。因此这里逐个参数钉死委托行为。
 *
 * <p><b>钉死的三件事</b>：
 * <ol>
 *   <li><b>参数原样透传</b>：4 个参数按原顺序原样转交，不许调换、不许做 trim / 兜底替换；</li>
 *   <li><b>返回值语义</b>：{@code deployProcess} 把引擎的 {@code Deployment} 收敛为部署 ID 字符串，
 *       调用方本来就只用 {@code getId()}，因此这层收敛不丢信息；</li>
 *   <li><b>不吞异常</b>：引擎抛什么就往上抛什么，适配器不 try-catch、不降级、不返回默认值。</li>
 * </ol>
 *
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FlowableEngineGatewayAdapter 委托契约")
@Tag("dev")
class FlowableEngineGatewayAdapterTest {

    private static final String PROCESS_KEY = "leaveProcess";
    private static final String PROCESS_NAME = "请假流程";
    private static final String BPMN_XML = "<?xml version=\"1.0\"?><definitions/>";
    private static final Integer MODEL_VERSION = 7;
    private static final String DEPLOYMENT_ID = "2501";

    @Mock
    private FlowableEngineService flowableEngineService;

    @Mock
    private Deployment deployment;

    @InjectMocks
    private FlowableEngineGatewayAdapter adapter;

    @Test
    @DisplayName("deployProcess：四个参数原样透传，返回引擎给出的部署 ID")
    void deployProcess_should_delegate_all_arguments_verbatim_and_return_deployment_id() {
        when(flowableEngineService.deployProcess(PROCESS_KEY, PROCESS_NAME, BPMN_XML, MODEL_VERSION))
                .thenReturn(deployment);
        when(deployment.getId()).thenReturn(DEPLOYMENT_ID);

        String deploymentId = adapter.deployProcess(PROCESS_KEY, PROCESS_NAME, BPMN_XML, MODEL_VERSION);

        assertThat(deploymentId).isEqualTo(DEPLOYMENT_ID);
        verify(flowableEngineService).deployProcess(PROCESS_KEY, PROCESS_NAME, BPMN_XML, MODEL_VERSION);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("deployProcess：modelVersion 为 null 时同样原样透传，不做兜底替换")
    void deployProcess_should_pass_null_model_version_through_untouched() {
        when(flowableEngineService.deployProcess(PROCESS_KEY, PROCESS_NAME, BPMN_XML, null))
                .thenReturn(deployment);
        when(deployment.getId()).thenReturn(DEPLOYMENT_ID);

        adapter.deployProcess(PROCESS_KEY, PROCESS_NAME, BPMN_XML, null);

        verify(flowableEngineService).deployProcess(PROCESS_KEY, PROCESS_NAME, BPMN_XML, null);
    }

    @Test
    @DisplayName("deployProcess：引擎部署失败时异常原样上抛，不吞不改写")
    void deployProcess_should_propagate_engine_exception() {
        RuntimeException boom = new RuntimeException("Errors while parsing: bad xml");
        when(flowableEngineService.deployProcess(PROCESS_KEY, PROCESS_NAME, BPMN_XML, MODEL_VERSION))
                .thenThrow(boom);

        assertThatThrownBy(() -> adapter.deployProcess(PROCESS_KEY, PROCESS_NAME, BPMN_XML, MODEL_VERSION))
                .isSameAs(boom);
    }

    @Test
    @DisplayName("undeployProcess：Key 原样透传给引擎的按 Key 删除")
    void undeployProcess_should_delegate_key_verbatim() {
        adapter.undeployProcess(PROCESS_KEY);

        verify(flowableEngineService).deleteProcessDefinitionByKey(PROCESS_KEY);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("undeployProcess：Key 为 null / 空白时也照常透传，幂等判断留在引擎侧")
    void undeployProcess_should_not_short_circuit_blank_key() {
        adapter.undeployProcess(null);
        adapter.undeployProcess("   ");

        verify(flowableEngineService).deleteProcessDefinitionByKey(null);
        verify(flowableEngineService).deleteProcessDefinitionByKey("   ");
    }

    @Test
    @DisplayName("undeployProcess：存在运行中实例导致删除失败时异常原样上抛")
    void undeployProcess_should_propagate_engine_exception() {
        RuntimeException boom = new RuntimeException("存在运行中的流程实例，无法取消发布: proc is running");
        doThrow(boom).when(flowableEngineService).deleteProcessDefinitionByKey(PROCESS_KEY);

        assertThatThrownBy(() -> adapter.undeployProcess(PROCESS_KEY))
                .isSameAs(boom);
    }

    // ====================  AD-002 第一批新增（TaskSignService 注入端口化） ====================

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "step-001";
    private static final String TASK_ID = "task-001";
    private static final String TARGET_USER_ID = "1001";
    private static final String SIGN_TYPE = "parallel";

    @Test
    @DisplayName("addSign：四个参数原样透传，signType 不做兜底替换")
    void addSign_should_delegate_all_arguments_verbatim() {
        adapter.addSign(INST_ID, STEP_ID, TARGET_USER_ID, SIGN_TYPE);

        verify(flowableEngineService).addSign(INST_ID, STEP_ID, TARGET_USER_ID, SIGN_TYPE);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("addSign：引擎抛出的异常原样上抛，不吞不改写")
    void addSign_should_propagate_engine_exception() {
        RuntimeException boom = new RuntimeException("流程实例无可操作任务: " + INST_ID);
        doThrow(boom).when(flowableEngineService).addSign(INST_ID, STEP_ID, TARGET_USER_ID, SIGN_TYPE);

        assertThatThrownBy(() -> adapter.addSign(INST_ID, STEP_ID, TARGET_USER_ID, SIGN_TYPE))
                .isSameAs(boom);
    }

    @Test
    @DisplayName("removeSign：三个参数按原顺序透传，不调换不折算")
    void removeSign_should_delegate_arguments_in_order() {
        adapter.removeSign(INST_ID, STEP_ID, TARGET_USER_ID);

        verify(flowableEngineService).removeSign(INST_ID, STEP_ID, TARGET_USER_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("removeSign：引擎抛出的异常原样上抛")
    void removeSign_should_propagate_engine_exception() {
        RuntimeException boom = new RuntimeException("未找到指定步骤任务: " + STEP_ID);
        doThrow(boom).when(flowableEngineService).removeSign(INST_ID, STEP_ID, TARGET_USER_ID);

        assertThatThrownBy(() -> adapter.removeSign(INST_ID, STEP_ID, TARGET_USER_ID))
                .isSameAs(boom);
    }

    @Test
    @DisplayName("getSignUsers：两参原样透传，返回列表不做加工")
    void getSignUsers_should_delegate_and_return_list_untouched() {
        java.util.List<String> users = java.util.List.of(TARGET_USER_ID);
        when(flowableEngineService.getSignUsers(INST_ID, STEP_ID)).thenReturn(users);

        assertThat(adapter.getSignUsers(INST_ID, STEP_ID)).isSameAs(users);
        verify(flowableEngineService).getSignUsers(INST_ID, STEP_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("getSignProgress：两参原样透传，返回 Map 不做加工")
    void getSignProgress_should_delegate_and_return_map_untouched() {
        java.util.Map<String, Object> progress = java.util.Map.of("totalCount", 3);
        when(flowableEngineService.getSignProgress(INST_ID, STEP_ID)).thenReturn(progress);

        assertThat(adapter.getSignProgress(INST_ID, STEP_ID)).isSameAs(progress);
        verify(flowableEngineService).getSignProgress(INST_ID, STEP_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("addCandidateUser：两参原样透传")
    void addCandidateUser_should_delegate_verbatim() {
        adapter.addCandidateUser(TASK_ID, TARGET_USER_ID);

        verify(flowableEngineService).addCandidateUser(TASK_ID, TARGET_USER_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("findTaskAssignee：Task 收敛为 assignee 字符串，不丢信息")
    void findTaskAssignee_should_converge_task_to_assignee() {
        org.flowable.task.api.Task task = org.mockito.Mockito.mock(org.flowable.task.api.Task.class);
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(task);
        when(task.getAssignee()).thenReturn(TARGET_USER_ID);

        assertThat(adapter.findTaskAssignee(TASK_ID)).isEqualTo(TARGET_USER_ID);
        verify(flowableEngineService).getTaskById(TASK_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("findTaskAssignee：任务不存在返回 null，不抛异常")
    void findTaskAssignee_should_return_null_when_task_missing() {
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(null);

        assertThat(adapter.findTaskAssignee(TASK_ID)).isNull();
    }

    @Test
    @DisplayName("findTaskAssignee：引擎查询异常原样上抛，兜底 catch 留在调用方")
    void findTaskAssignee_should_propagate_engine_exception() {
        RuntimeException boom = new RuntimeException("engine query failed");
        when(flowableEngineService.getTaskById(TASK_ID)).thenThrow(boom);

        assertThatThrownBy(() -> adapter.findTaskAssignee(TASK_ID))
                .isSameAs(boom);
    }

    // ====================  AD-002 第二批新增（执行/转交/委托/回退服务注入端口化） ====================

    @Test
    @DisplayName("findTaskById：Task 收敛为 EngineTask 三字段投影，不丢信息")
    void findTaskById_should_converge_task_to_engine_task_projection() {
        org.flowable.task.api.Task task = org.mockito.Mockito.mock(org.flowable.task.api.Task.class);
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(task);
        when(task.getId()).thenReturn(TASK_ID);
        when(task.getTaskDefinitionKey()).thenReturn(STEP_ID);
        when(task.getAssignee()).thenReturn(TARGET_USER_ID);

        org.flowengine.workflow.domain.model.task.EngineTask projected = adapter.findTaskById(TASK_ID);

        assertThat(projected).isNotNull();
        assertThat(projected.taskId()).isEqualTo(TASK_ID);
        assertThat(projected.stepId()).isEqualTo(STEP_ID);
        assertThat(projected.assignee()).isEqualTo(TARGET_USER_ID);
        verify(flowableEngineService).getTaskById(TASK_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("findTaskById：任务不存在返回 null（与迁移前 Task==null 判断等价）")
    void findTaskById_should_return_null_when_task_missing() {
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(null);

        assertThat(adapter.findTaskById(TASK_ID)).isNull();
    }

    @Test
    @DisplayName("findTaskById：任务存在但无办理人时投影非 null、assignee 为 null，两种情况不混淆")
    void findTaskById_should_distinguish_missing_task_from_null_assignee() {
        org.flowable.task.api.Task task = org.mockito.Mockito.mock(org.flowable.task.api.Task.class);
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(task);
        when(task.getId()).thenReturn(TASK_ID);
        when(task.getTaskDefinitionKey()).thenReturn(STEP_ID);
        when(task.getAssignee()).thenReturn(null);

        org.flowengine.workflow.domain.model.task.EngineTask projected = adapter.findTaskById(TASK_ID);

        assertThat(projected).isNotNull();
        assertThat(projected.assignee()).isNull();
    }

    @Test
    @DisplayName("listActiveTasksByInstanceId：逐元素收敛为投影，顺序原样保留")
    void listActiveTasksByInstanceId_should_converge_each_task_preserving_order() {
        org.flowable.task.api.Task first = org.mockito.Mockito.mock(org.flowable.task.api.Task.class);
        org.flowable.task.api.Task second = org.mockito.Mockito.mock(org.flowable.task.api.Task.class);
        when(first.getId()).thenReturn("task-a");
        when(first.getTaskDefinitionKey()).thenReturn("step-a");
        when(first.getAssignee()).thenReturn("1001");
        when(second.getId()).thenReturn("task-b");
        when(second.getTaskDefinitionKey()).thenReturn("step-b");
        when(second.getAssignee()).thenReturn(null);
        when(flowableEngineService.listActiveTasksByInstanceId(INST_ID))
                .thenReturn(java.util.List.of(first, second));

        java.util.List<org.flowengine.workflow.domain.model.task.EngineTask> projected =
                adapter.listActiveTasksByInstanceId(INST_ID);

        assertThat(projected).hasSize(2);
        assertThat(projected.get(0).taskId()).isEqualTo("task-a");
        assertThat(projected.get(0).stepId()).isEqualTo("step-a");
        assertThat(projected.get(0).assignee()).isEqualTo("1001");
        assertThat(projected.get(1).taskId()).isEqualTo("task-b");
        assertThat(projected.get(1).assignee()).isNull();
        verify(flowableEngineService).listActiveTasksByInstanceId(INST_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("listActiveTasksByInstanceId：引擎返回 null 时原样返回 null，不做兜底替换")
    void listActiveTasksByInstanceId_should_return_null_when_engine_returns_null() {
        when(flowableEngineService.listActiveTasksByInstanceId(INST_ID)).thenReturn(null);

        assertThat(adapter.listActiveTasksByInstanceId(INST_ID)).isNull();
    }

    @Test
    @DisplayName("redirectToStep：两参原样透传，布尔返回值不做加工")
    void redirectToStep_should_delegate_verbatim() {
        when(flowableEngineService.redirectToStep(INST_ID, STEP_ID)).thenReturn(true);

        assertThat(adapter.redirectToStep(INST_ID, STEP_ID)).isTrue();
        verify(flowableEngineService).redirectToStep(INST_ID, STEP_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("rejectToPreviousStep：两参原样透传")
    void rejectToPreviousStep_should_delegate_verbatim() {
        adapter.rejectToPreviousStep(TASK_ID, "不同意");

        verify(flowableEngineService).rejectToPreviousStep(TASK_ID, "不同意");
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("rejectTask：三参按引擎签名顺序原样透传，适配器不做任何折算")
    void rejectTask_should_delegate_verbatim_in_engine_parameter_order() {
        adapter.rejectTask(TASK_ID, "reason-arg", "step-arg");

        verify(flowableEngineService).rejectTask(TASK_ID, "reason-arg", "step-arg");
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("rejectTask：引擎异常原样上抛，不吞不降级")
    void rejectTask_should_propagate_engine_exception() {
        RuntimeException boom = new RuntimeException("task not found");
        org.mockito.Mockito.doThrow(boom).when(flowableEngineService)
                .rejectTask(TASK_ID, "reason-arg", "step-arg");

        assertThatThrownBy(() -> adapter.rejectTask(TASK_ID, "reason-arg", "step-arg"))
                .isSameAs(boom);
    }

    @Test
    @DisplayName("getRejectableSteps：单参原样透传，Map 列表返回值不做加工")
    void getRejectableSteps_should_delegate_verbatim() {
        java.util.List<java.util.Map<String, Object>> steps =
                java.util.List.of(java.util.Map.of("stepId", STEP_ID));
        when(flowableEngineService.getRejectableSteps(TASK_ID)).thenReturn(steps);

        assertThat(adapter.getRejectableSteps(TASK_ID)).isSameAs(steps);
        verify(flowableEngineService).getRejectableSteps(TASK_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("getPreviousSourceStep：单参原样透传，Map 返回值不做加工")
    void getPreviousSourceStep_should_delegate_verbatim() {
        java.util.Map<String, Object> source = java.util.Map.of("stepId", STEP_ID);
        when(flowableEngineService.getPreviousSourceStep(TASK_ID)).thenReturn(source);

        assertThat(adapter.getPreviousSourceStep(TASK_ID)).isSameAs(source);
        verify(flowableEngineService).getPreviousSourceStep(TASK_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("withdrawProcess：三参原样透传")
    void withdrawProcess_should_delegate_verbatim() {
        adapter.withdrawProcess(INST_ID, TARGET_USER_ID, "撤回意见");

        verify(flowableEngineService).withdrawProcess(INST_ID, TARGET_USER_ID, "撤回意见");
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("claimTask：两参原样透传")
    void claimTask_should_delegate_verbatim() {
        adapter.claimTask(TASK_ID, TARGET_USER_ID);

        verify(flowableEngineService).claimTask(TASK_ID, TARGET_USER_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("unclaimTask：单参原样透传")
    void unclaimTask_should_delegate_verbatim() {
        adapter.unclaimTask(TASK_ID);

        verify(flowableEngineService).unclaimTask(TASK_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("removeCandidateUser：两参原样透传")
    void removeCandidateUser_should_delegate_verbatim() {
        adapter.removeCandidateUser(TASK_ID, TARGET_USER_ID);

        verify(flowableEngineService).removeCandidateUser(TASK_ID, TARGET_USER_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("transferTask：两参原样透传")
    void transferTask_should_delegate_verbatim() {
        adapter.transferTask(TASK_ID, TARGET_USER_ID);

        verify(flowableEngineService).transferTask(TASK_ID, TARGET_USER_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("delegateTask：两参原样透传")
    void delegateTask_should_delegate_verbatim() {
        adapter.delegateTask(TASK_ID, TARGET_USER_ID);

        verify(flowableEngineService).delegateTask(TASK_ID, TARGET_USER_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    // ====================  AD-002 第三批新增（TaskSupportService 注入端口化） ====================

    @Test
    @DisplayName("findHistoricTaskById：HistoricTaskInstance 收敛为 EngineTask 三字段投影")
    void findHistoricTaskById_should_converge_historic_task_to_projection() {
        org.flowable.task.api.history.HistoricTaskInstance ht =
                org.mockito.Mockito.mock(org.flowable.task.api.history.HistoricTaskInstance.class);
        when(flowableEngineService.getHistoricTaskById(TASK_ID)).thenReturn(ht);
        when(ht.getId()).thenReturn(TASK_ID);
        when(ht.getTaskDefinitionKey()).thenReturn(STEP_ID);
        when(ht.getAssignee()).thenReturn(TARGET_USER_ID);

        org.flowengine.workflow.domain.model.task.EngineTask projected = adapter.findHistoricTaskById(TASK_ID);

        assertThat(projected).isNotNull();
        assertThat(projected.taskId()).isEqualTo(TASK_ID);
        assertThat(projected.stepId()).isEqualTo(STEP_ID);
        assertThat(projected.assignee()).isEqualTo(TARGET_USER_ID);
        verify(flowableEngineService).getHistoricTaskById(TASK_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("findHistoricTaskById：历史任务不存在返回 null（与迁移前 HistoricTaskInstance==null 等价）")
    void findHistoricTaskById_should_return_null_when_missing() {
        when(flowableEngineService.getHistoricTaskById(TASK_ID)).thenReturn(null);

        assertThat(adapter.findHistoricTaskById(TASK_ID)).isNull();
        verify(flowableEngineService).getHistoricTaskById(TASK_ID);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("findHistoricTaskById：任务存在但无办理人时投影非 null、assignee 为 null，两种情况不混淆")
    void findHistoricTaskById_should_distinguish_missing_from_null_assignee() {
        org.flowable.task.api.history.HistoricTaskInstance ht =
                org.mockito.Mockito.mock(org.flowable.task.api.history.HistoricTaskInstance.class);
        when(flowableEngineService.getHistoricTaskById(TASK_ID)).thenReturn(ht);
        when(ht.getId()).thenReturn(TASK_ID);
        when(ht.getTaskDefinitionKey()).thenReturn(STEP_ID);
        when(ht.getAssignee()).thenReturn(null);

        org.flowengine.workflow.domain.model.task.EngineTask projected = adapter.findHistoricTaskById(TASK_ID);

        assertThat(projected).isNotNull();
        assertThat(projected.assignee()).isNull();
    }
}
