package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FlowableEngineGatewayAdapter} 第十批新增方法委托契约测试。
 *
 * <p>钉死两个薄委托：getPendingTasksByInstanceAndUser 两参原样转交（键集由引擎侧承载，
 * 不做加工）、backTask 两参原样转交（任务不存在异常不吞原样上抛）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FlowableEngineGatewayAdapter 委托契约（第十批）")
@Tag("dev")
class FlowableEngineGatewayAdapterBatch10Test {

    @Mock
    private FlowableEngineService flowableEngineService;

    @InjectMocks
    private FlowableEngineGatewayAdapter adapter;

    @Test
    @DisplayName("getPendingTasksByInstanceAndUser：两参原样转交，返回值不做加工")
    void 按实例和用户查待办委托() {
        List<Map<String, Object>> pending = List.of(Map.of("taskId", "T1", "assignee", "1001"));
        when(flowableEngineService.getPendingTasksByInstanceAndUser("INST-1", "1001")).thenReturn(pending);

        assertThat(adapter.getPendingTasksByInstanceAndUser("INST-1", "1001")).isSameAs(pending);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("getPendingTasksByInstanceAndUser：引擎异常原样上抛，不吞不兜底")
    void 按实例和用户查待办异常不吞() {
        when(flowableEngineService.getPendingTasksByInstanceAndUser("INST-1", "1001"))
                .thenThrow(new RuntimeException("engine down"));

        assertThatThrownBy(() -> adapter.getPendingTasksByInstanceAndUser("INST-1", "1001"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("engine down");
    }

    @Test
    @DisplayName("backTask：两参原样转交（reason 可空透传），异常不吞")
    void backTask委托() {
        adapter.backTask("TASK-1", "材料不齐");
        verify(flowableEngineService).backTask("TASK-1", "材料不齐");
        verifyNoMoreInteractions(flowableEngineService);

        adapter.backTask("TASK-2", null);
        verify(flowableEngineService).backTask("TASK-2", null);
    }

    @Test
    @DisplayName("backTask：任务不存在异常原样上抛，文案由引擎侧承载")
    void backTask异常不吞() {
        doThrow(new org.flowable.common.engine.api.FlowableObjectNotFoundException("任务不存在: TASK-1"))
                .when(flowableEngineService).backTask("TASK-1", null);

        assertThatThrownBy(() -> adapter.backTask("TASK-1", null))
                .isInstanceOf(org.flowable.common.engine.api.FlowableObjectNotFoundException.class)
                .hasMessage("任务不存在: TASK-1");
    }
}