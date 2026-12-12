package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.EngineHistoricActivity;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.engine.repository.ProcessDefinition;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link FlowableEngineGatewayAdapter} wfapi1 新增方法委托契约
 * （M3 workflow api 层瘦身：ExternalUseLegacy/ProcessDefinition/ModelIdResolver 改绑端口）。
 *
 * <p>锁住：getPendingTasksByInstanceId/forwardTask 原样透传（同一实例/三参位）、
 * getHistoricActiveActivities 逐元素投影收敛（五字段 + 系统默认时区时间转换 + null 保留 + 顺序不重排）、
 * findDeploymentIdByProcessDefinitionId 类型收敛（定义不存在返回 null、异常不吞）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FlowableEngineGatewayAdapter 委托契约（wfapi1）")
@Tag("dev")
class FlowableEngineGatewayAdapterWfapi1Test {

    @Mock
    private FlowableEngineService flowableEngineService;

    @InjectMocks
    private FlowableEngineGatewayAdapter adapter;

    @Test
    @DisplayName("getPendingTasksByInstanceId：单参原样转交，返回同一实例不加工")
    void 待办任务薄委托() {
        List<Map<String, Object>> pending = List.of(Map.of("taskId", "t1"));
        when(flowableEngineService.getPendingTasksByInstanceId("i1")).thenReturn(pending);
        assertThat(adapter.getPendingTasksByInstanceId("i1")).isSameAs(pending);
        verify(flowableEngineService).getPendingTasksByInstanceId("i1");
    }

    @Test
    @DisplayName("forwardTask：三参原样转交，异常不吞（任务不存在文案由引擎侧承载）")
    void 转发任务薄委托() {
        adapter.forwardTask("t1", "u2", "转发原因");
        verify(flowableEngineService).forwardTask("t1", "u2", "转发原因");

        org.mockito.Mockito.doThrow(new RuntimeException("任务不存在: t9"))
                .when(flowableEngineService).forwardTask("t9", "u2", null);
        assertThatThrownBy(() -> adapter.forwardTask("t9", "u2", null))
                .hasMessage("任务不存在: t9");
    }

    @Test
    @DisplayName("getHistoricActiveActivities：逐元素五字段投影收敛，时间按系统默认时区，顺序保持")
    void 历史活动投影收敛() {
        Date start = new Date(1765500000000L);
        Date end = new Date(1765503600000L);
        HistoricActivityInstance a1 = mock(HistoricActivityInstance.class);
        when(a1.getActivityId()).thenReturn("a1");
        when(a1.getActivityType()).thenReturn("userTask");
        when(a1.getActivityName()).thenReturn("审批");
        when(a1.getStartTime()).thenReturn(start);
        when(a1.getEndTime()).thenReturn(end);
        HistoricActivityInstance a2 = mock(HistoricActivityInstance.class);
        when(a2.getActivityId()).thenReturn("a2");
        when(a2.getActivityType()).thenReturn("userTask");
        when(a2.getActivityName()).thenReturn(null);
        when(a2.getStartTime()).thenReturn(null);
        when(a2.getEndTime()).thenReturn(null);
        when(flowableEngineService.getHistoricActiveActivities("i1")).thenReturn(List.of(a1, a2));

        List<EngineHistoricActivity> result = adapter.getHistoricActiveActivities("i1");
        assertThat(result).hasSize(2);
        assertThat(result.get(0).activityId()).isEqualTo("a1");
        assertThat(result.get(0).activityType()).isEqualTo("userTask");
        assertThat(result.get(0).activityName()).isEqualTo("审批");
        assertThat(result.get(0).startTime())
                .isEqualTo(LocalDateTime.ofInstant(start.toInstant(), ZoneId.systemDefault()));
        assertThat(result.get(0).endTime())
                .isEqualTo(LocalDateTime.ofInstant(end.toInstant(), ZoneId.systemDefault()));
        assertThat(result.get(1).activityId()).isEqualTo("a2");
        assertThat(result.get(1).activityName()).isNull();
        assertThat(result.get(1).startTime()).isNull();
        assertThat(result.get(1).endTime()).isNull();
    }

    @Test
    @DisplayName("getHistoricActiveActivities：引擎返回 null 时原样返回 null，异常不吞")
    void 历史活动null与异常口径() {
        when(flowableEngineService.getHistoricActiveActivities("i1")).thenReturn(null);
        assertThat(adapter.getHistoricActiveActivities("i1")).isNull();

        when(flowableEngineService.getHistoricActiveActivities("i2")).thenThrow(new RuntimeException("engine down"));
        assertThatThrownBy(() -> adapter.getHistoricActiveActivities("i2")).hasMessage("engine down");
    }

    @Test
    @DisplayName("findDeploymentIdByProcessDefinitionId：定义存在取 deploymentId，不存在返回 null，异常不吞")
    void 部署ID反查类型收敛() {
        ProcessDefinition pd = mock(ProcessDefinition.class);
        when(pd.getDeploymentId()).thenReturn("7503");
        when(flowableEngineService.getProcessDefinition("key:1:2506")).thenReturn(pd);
        assertThat(adapter.findDeploymentIdByProcessDefinitionId("key:1:2506")).isEqualTo("7503");

        when(flowableEngineService.getProcessDefinition("key:2:9999")).thenReturn(null);
        assertThat(adapter.findDeploymentIdByProcessDefinitionId("key:2:9999")).isNull();

        when(flowableEngineService.getProcessDefinition("key:3:1")).thenThrow(new RuntimeException("engine down"));
        assertThatThrownBy(() -> adapter.findDeploymentIdByProcessDefinitionId("key:3:1"))
                .hasMessage("engine down");
    }
}