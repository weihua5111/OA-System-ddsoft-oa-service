package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.definition.EngineProcessDefinition;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.task.api.Task;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FlowableEngineGatewayAdapter} 第八批新增方法委托契约
 * （TaskNextStep/Model 注入端口化）。
 *
 * <p>锁住：findInstIdByProcInstId null 语义、findProcessDefinition 投影收敛
 * （定义不存在返回 null、key 为 null 不混淆）、三个 Map 读侧原样透传（同一实例）、
 * 引擎清理两方法异常不吞、EngineTask 扩展 processDefinitionId 后运行时/历史两路收敛。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FlowableEngineGatewayAdapter 委托契约（第八批）")
@Tag("dev")
class FlowableEngineGatewayAdapterBatch8Test {

    @Mock
    private FlowableEngineService flowableEngineService;

    @InjectMocks
    private FlowableEngineGatewayAdapter adapter;

    @Test
    @DisplayName("findInstIdByProcInstId：单参原样转交，查不到返回 null 不兜底，异常不吞")
    void 业务键反查薄委托() {
        when(flowableEngineService.findInstIdByProcInstId("proc-1")).thenReturn("inst-1");
        assertThat(adapter.findInstIdByProcInstId("proc-1")).isEqualTo("inst-1");

        when(flowableEngineService.findInstIdByProcInstId("proc-2")).thenReturn(null);
        assertThat(adapter.findInstIdByProcInstId("proc-2")).isNull();

        when(flowableEngineService.findInstIdByProcInstId("proc-3")).thenThrow(new RuntimeException("engine down"));
        assertThatThrownBy(() -> adapter.findInstIdByProcInstId("proc-3"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("engine down");
    }

    @Test
    @DisplayName("findProcessDefinition：定义存在收敛 key，定义不存在返回 null，key 为 null 不与不存在混淆")
    void 流程定义投影收敛() {
        ProcessDefinition pd = mock(ProcessDefinition.class);
        when(pd.getKey()).thenReturn("leaveProcess");
        when(flowableEngineService.getProcessDefinition("pd-1")).thenReturn(pd);
        assertThat(adapter.findProcessDefinition("pd-1"))
                .isEqualTo(new EngineProcessDefinition("leaveProcess"));

        ProcessDefinition noKey = mock(ProcessDefinition.class);
        when(noKey.getKey()).thenReturn(null);
        when(flowableEngineService.getProcessDefinition("pd-2")).thenReturn(noKey);
        assertThat(adapter.findProcessDefinition("pd-2"))
                .isEqualTo(new EngineProcessDefinition(null));

        when(flowableEngineService.getProcessDefinition("pd-3")).thenReturn(null);
        assertThat(adapter.findProcessDefinition("pd-3")).isNull();
    }

    @Test
    @DisplayName("getNextStepInfosByTaskId / getAllUserTasksByTaskId：Map 列表同一实例原样透传")
    void 下一步与自由提交读侧透传() {
        List<Map<String, Object>> next = List.of(Map.of("stepId", "s1"));
        Map<String, Object> variables = Map.of("k", "v");
        when(flowableEngineService.getNextStepInfosByTaskId("t1", variables)).thenReturn(next);
        assertThat(adapter.getNextStepInfosByTaskId("t1", variables)).isSameAs(next);

        List<Map<String, Object>> all = List.of(Map.of("stepId", "s2"));
        when(flowableEngineService.getAllUserTasksByTaskId("t1")).thenReturn(all);
        assertThat(adapter.getAllUserTasksByTaskId("t1")).isSameAs(all);

        when(flowableEngineService.getNextStepInfosByTaskId("t2", variables)).thenReturn(null);
        assertThat(adapter.getNextStepInfosByTaskId("t2", variables)).isNull();
    }

    @Test
    @DisplayName("getCandidateUsersBatch：两参原样转交，null 返回不兜底")
    void 候选用户批量透传() {
        List<String> stepIds = List.of("s1", "s2");
        Map<String, List<String>> candidates = Map.of("s1", List.of("1001"));
        when(flowableEngineService.getCandidateUsersBatch(stepIds, "leaveProcess")).thenReturn(candidates);
        assertThat(adapter.getCandidateUsersBatch(stepIds, "leaveProcess")).isSameAs(candidates);

        when(flowableEngineService.getCandidateUsersBatch(stepIds, "none")).thenReturn(null);
        assertThat(adapter.getCandidateUsersBatch(stepIds, "none")).isNull();
    }

    @Test
    @DisplayName("cleanHistoricDataByDeploymentId / deleteDeployment：单参原样转交，异常不吞")
    void 引擎清理薄委托() {
        adapter.cleanHistoricDataByDeploymentId("dep-1");
        verify(flowableEngineService).cleanHistoricDataByDeploymentId("dep-1");
        adapter.deleteDeployment("dep-1");
        verify(flowableEngineService).deleteDeployment("dep-1");
        verifyNoMoreInteractions(flowableEngineService);

        org.mockito.Mockito.doThrow(new RuntimeException("engine down"))
                .when(flowableEngineService).deleteDeployment("dep-2");
        assertThatThrownBy(() -> adapter.deleteDeployment("dep-2"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("engine down");
    }

    @Test
    @DisplayName("findTaskById：EngineTask 扩展 processDefinitionId 后六字段收敛，任务不存在返回 null")
    void 运行时任务六字段收敛() {
        Task task = mock(Task.class);
        when(task.getId()).thenReturn("t1");
        when(task.getTaskDefinitionKey()).thenReturn("s1");
        when(task.getAssignee()).thenReturn("1001");
        when(task.getName()).thenReturn("部门审批");
        when(task.getProcessInstanceId()).thenReturn("proc-001");
        when(task.getProcessDefinitionId()).thenReturn("pd-001");
        when(flowableEngineService.getTaskById("t1")).thenReturn(task);

        assertThat(adapter.findTaskById("t1"))
                .isEqualTo(new EngineTask("t1", "s1", "1001", "部门审批", "proc-001", "pd-001"));

        when(flowableEngineService.getTaskById("t2")).thenReturn(null);
        assertThat(adapter.findTaskById("t2")).isNull();
    }

    @Test
    @DisplayName("findHistoricTaskById：历史任务同步收敛 processDefinitionId，null 语义不变")
    void 历史任务六字段收敛() {
        HistoricTaskInstance ht = mock(HistoricTaskInstance.class);
        when(ht.getId()).thenReturn("t9");
        when(ht.getTaskDefinitionKey()).thenReturn("s9");
        when(ht.getAssignee()).thenReturn("1002");
        when(ht.getName()).thenReturn("历史步骤");
        when(ht.getProcessInstanceId()).thenReturn("proc-009");
        when(ht.getProcessDefinitionId()).thenReturn("pd-009");
        when(flowableEngineService.getHistoricTaskById("t9")).thenReturn(ht);

        assertThat(adapter.findHistoricTaskById("t9"))
                .isEqualTo(new EngineTask("t9", "s9", "1002", "历史步骤", "proc-009", "pd-009"));

        when(flowableEngineService.getHistoricTaskById("t10")).thenReturn(null);
        assertThat(adapter.findHistoricTaskById("t10")).isNull();
    }
}