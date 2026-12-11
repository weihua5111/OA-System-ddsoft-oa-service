package org.flowengine.workflow.infrastructure.adapter;

import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.task.api.Task;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.flowengine.workflow.domain.model.instance.EngineHistoricActivity;
import org.flowengine.workflow.domain.model.instance.EngineHistoricProcessInstance;
import org.flowengine.workflow.domain.model.task.EngineHistoricTask;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FlowableEngineGatewayAdapter} 第六批新增方法的委托契约测试
 * （SubmitPostProcess/StartStep/ProcessInfo 注入端口化）。
 *
 * <p>钉死：历史实例/活动/任务投影逐字段收敛（时间按系统默认时区转 LocalDateTime，
 * 与迁移前应用层 toLocalDateTime 同口径）、null 语义原样透传、异常不吞、
 * EngineTask 扩展 name/processInstanceId 后既有三字段不漂移。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FlowableEngineGatewayAdapter 委托契约（第六批）")
@Tag("dev")
class FlowableEngineGatewayAdapterBatch6Test {

    @Mock
    private FlowableEngineService flowableEngineService;

    @InjectMocks
    private FlowableEngineGatewayAdapter adapter;

    private static Date date(LocalDateTime t) {
        return Date.from(t.atZone(ZoneId.systemDefault()).toInstant());
    }

    @Test
    @DisplayName("findHistoricProcessInstance：endTime 按系统时区收敛；历史实例不存在返回 null")
    void 历史实例投影收敛() {
        LocalDateTime end = LocalDateTime.of(2026, 12, 1, 10, 0, 0);
        HistoricProcessInstance hpi = mock(HistoricProcessInstance.class);
        when(hpi.getEndTime()).thenReturn(date(end));
        when(flowableEngineService.getHistoricProcessInstance("proc-001")).thenReturn(hpi);

        EngineHistoricProcessInstance result = adapter.findHistoricProcessInstance("proc-001");

        assertThat(result).isNotNull();
        assertThat(result.endTime()).isEqualTo(end);
        verify(flowableEngineService).getHistoricProcessInstance("proc-001");
        verifyNoMoreInteractions(flowableEngineService);

        when(flowableEngineService.getHistoricProcessInstance("proc-002")).thenReturn(null);
        assertThat(adapter.findHistoricProcessInstance("proc-002")).isNull();
    }

    @Test
    @DisplayName("findHistoricProcessInstance：引擎异常原样上抛，不吞不兜底")
    void 历史实例异常不吞() {
        when(flowableEngineService.getHistoricProcessInstance("proc-001"))
                .thenThrow(new RuntimeException("engine down"));

        assertThatThrownBy(() -> adapter.findHistoricProcessInstance("proc-001"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("engine down");
    }

    @Test
    @DisplayName("countHistoricProcessInstances：单参原样转交，计数不做加工")
    void 历史实例计数薄委托() {
        when(flowableEngineService.countHistoricProcessInstances("inst-001")).thenReturn(3L);

        assertThat(adapter.countHistoricProcessInstances("inst-001")).isEqualTo(3L);

        verify(flowableEngineService).countHistoricProcessInstances("inst-001");
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("listAllHistoricActivities：五字段逐元素收敛，null 时间保留；引擎 null 原样透传")
    void 历史活动投影收敛() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 10, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 1, 11, 0, 0);
        HistoricActivityInstance act = mock(HistoricActivityInstance.class);
        when(act.getActivityId()).thenReturn("s1");
        when(act.getActivityType()).thenReturn("userTask");
        when(act.getActivityName()).thenReturn("部门审批");
        when(act.getStartTime()).thenReturn(date(start));
        when(act.getEndTime()).thenReturn(date(end));
        HistoricActivityInstance running = mock(HistoricActivityInstance.class);
        when(running.getActivityId()).thenReturn("s2");
        when(running.getActivityType()).thenReturn("userTask");
        when(running.getActivityName()).thenReturn(null);
        when(running.getStartTime()).thenReturn(date(start));
        when(running.getEndTime()).thenReturn(null);
        when(flowableEngineService.listAllHistoricActivities("proc-001")).thenReturn(List.of(act, running));

        List<EngineHistoricActivity> result = adapter.listAllHistoricActivities("proc-001");

        assertThat(result).hasSize(2);
        assertThat(result.get(0)).isEqualTo(new EngineHistoricActivity("s1", "userTask", "部门审批", start, end));
        assertThat(result.get(1)).isEqualTo(new EngineHistoricActivity("s2", "userTask", null, start, null));

        when(flowableEngineService.listAllHistoricActivities("proc-002")).thenReturn(null);
        assertThat(adapter.listAllHistoricActivities("proc-002")).isNull();
    }

    @Test
    @DisplayName("listHistoricTasks：四字段逐元素收敛，null 时间保留；引擎 null 原样透传")
    void 历史任务投影收敛() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 10, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 1, 11, 0, 0);
        HistoricTaskInstance task = mock(HistoricTaskInstance.class);
        when(task.getTaskDefinitionKey()).thenReturn("s1");
        when(task.getAssignee()).thenReturn("1001");
        when(task.getStartTime()).thenReturn(date(start));
        when(task.getEndTime()).thenReturn(date(end));
        when(flowableEngineService.listHistoricTasks("proc-001")).thenReturn(List.of(task));

        List<EngineHistoricTask> result = adapter.listHistoricTasks("proc-001");

        assertThat(result).containsExactly(new EngineHistoricTask("s1", "1001", start, end));

        when(flowableEngineService.listHistoricTasks("proc-002")).thenReturn(null);
        assertThat(adapter.listHistoricTasks("proc-002")).isNull();
    }

    @Test
    @DisplayName("getRunningActiveActivities / isProcessFinished：原样转交，异常不吞")
    void 运行活动与结束判定薄委托() {
        when(flowableEngineService.getRunningActiveActivities("proc-001")).thenReturn(List.of("s1", "s2"));
        assertThat(adapter.getRunningActiveActivities("proc-001")).containsExactly("s1", "s2");

        when(flowableEngineService.isProcessFinished("proc-001")).thenReturn(true);
        assertThat(adapter.isProcessFinished("proc-001")).isTrue();

        when(flowableEngineService.isProcessFinished("proc-002")).thenThrow(new RuntimeException("engine down"));
        assertThatThrownBy(() -> adapter.isProcessFinished("proc-002"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("engine down");
    }

    @Test
    @DisplayName("findTaskById：EngineTask 扩展 name/processInstanceId 后五字段收敛，任务不存在返回 null")
    void 运行时任务五字段收敛() {
        Task task = mock(Task.class);
        when(task.getId()).thenReturn("t1");
        when(task.getTaskDefinitionKey()).thenReturn("s1");
        when(task.getAssignee()).thenReturn("1001");
        when(task.getName()).thenReturn("部门审批");
        when(task.getProcessInstanceId()).thenReturn("proc-001");
        when(flowableEngineService.getTaskById("t1")).thenReturn(task);

        assertThat(adapter.findTaskById("t1"))
                .isEqualTo(new EngineTask("t1", "s1", "1001", "部门审批", "proc-001", null));

        when(flowableEngineService.getTaskById("t2")).thenReturn(null);
        assertThat(adapter.findTaskById("t2")).isNull();
    }

    @Test
    @DisplayName("listActiveTasksByInstanceId / findHistoricTaskById：扩展字段同步收敛，null 语义不变")
    void 活动任务列表与历史任务扩展字段() {
        Task task = mock(Task.class);
        when(task.getId()).thenReturn("t1");
        when(task.getTaskDefinitionKey()).thenReturn("s1");
        when(task.getAssignee()).thenReturn(null);
        when(task.getName()).thenReturn("步骤1");
        when(task.getProcessInstanceId()).thenReturn("proc-001");
        when(flowableEngineService.listActiveTasksByInstanceId("proc-001")).thenReturn(List.of(task));

        assertThat(adapter.listActiveTasksByInstanceId("proc-001"))
                .containsExactly(new EngineTask("t1", "s1", null, "步骤1", "proc-001", null));

        HistoricTaskInstance ht = mock(HistoricTaskInstance.class);
        when(ht.getId()).thenReturn("t9");
        when(ht.getTaskDefinitionKey()).thenReturn("s9");
        when(ht.getAssignee()).thenReturn("1002");
        when(ht.getName()).thenReturn("历史步骤");
        when(ht.getProcessInstanceId()).thenReturn("proc-009");
        when(flowableEngineService.getHistoricTaskById("t9")).thenReturn(ht);

        assertThat(adapter.findHistoricTaskById("t9"))
                .isEqualTo(new EngineTask("t9", "s9", "1002", "历史步骤", "proc-009", null));
    }
}