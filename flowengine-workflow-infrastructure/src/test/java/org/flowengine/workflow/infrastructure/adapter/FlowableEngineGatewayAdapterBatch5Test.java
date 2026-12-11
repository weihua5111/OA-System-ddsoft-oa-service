package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FlowableEngineGatewayAdapter} 第五批新增方法的委托契约测试
 * （TaskQueryService / ProcessDefinitionApplicationService 注入端口化）。
 *
 * <p>钉死薄委托：任务变量与部署信息四条查询原样转交 FlowableEngineService，
 * 返回值不加工（含引擎服务内部兜底口径）、异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FlowableEngineGatewayAdapter 委托契约（第五批）")
@Tag("dev")
class FlowableEngineGatewayAdapterBatch5Test {

    @Mock
    private FlowableEngineService flowableEngineService;

    @InjectMocks
    private FlowableEngineGatewayAdapter adapter;

    @Test
    @DisplayName("getTaskVariables：单参原样转交，变量 Map 不加工")
    void getTaskVariables薄委托() {
        Map<String, Object> vars = Map.of("k", "v");
        when(flowableEngineService.getTaskVariables("task-001")).thenReturn(vars);

        assertThat(adapter.getTaskVariables("task-001")).isSameAs(vars);

        verify(flowableEngineService).getTaskVariables("task-001");
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("getDeploymentCategoryBatch：集合原样转交，映射不加工")
    void getDeploymentCategoryBatch薄委托() {
        Set<String> ids = Set.of("dep1");
        Map<String, String> categories = Map.of("dep1", "mk");
        when(flowableEngineService.getDeploymentCategoryBatch(ids)).thenReturn(categories);

        assertThat(adapter.getDeploymentCategoryBatch(ids)).isSameAs(categories);

        verify(flowableEngineService).getDeploymentCategoryBatch(ids);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("getDeploymentTimeBatch：集合原样转交，映射不加工")
    void getDeploymentTimeBatch薄委托() {
        Set<String> ids = Set.of("dep1");
        Map<String, Long> times = Map.of("dep1", 123L);
        when(flowableEngineService.getDeploymentTimeBatch(ids)).thenReturn(times);

        assertThat(adapter.getDeploymentTimeBatch(ids)).isSameAs(times);

        verify(flowableEngineService).getDeploymentTimeBatch(ids);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("getDeploymentCategory：单参原样转交，异常不吞")
    void getDeploymentCategory薄委托() {
        when(flowableEngineService.getDeploymentCategory("dep1")).thenReturn("mk");

        assertThat(adapter.getDeploymentCategory("dep1")).isEqualTo("mk");
        verify(flowableEngineService).getDeploymentCategory("dep1");

        when(flowableEngineService.getDeploymentCategory("bad")).thenThrow(new RuntimeException("引擎故障"));
        assertThatThrownBy(() -> adapter.getDeploymentCategory("bad"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("引擎故障");
    }
}