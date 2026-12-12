package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.definition.EngineDeployedDefinition;
import org.flowengine.workflow.domain.model.instance.EngineProcessInstance;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.runtime.ProcessInstance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FlowableEngineGatewayAdapter} 第九批新增方法委托契约测试。
 *
 * <p>钉死三个薄委托：startProcessInstanceWithResult 的
 * ProcessInstance→EngineProcessInstance 类型收敛（null 语义与引擎返回对象一一对应）、
 * deployEditorResource 五参原样转交 + Deployment→deploymentId 收敛、
 * findLatestDefinitionByDeploymentId 的 key/version 投影；引擎异常不吞原样上抛。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FlowableEngineGatewayAdapter 委托契约（第九批）")
@Tag("dev")
class FlowableEngineGatewayAdapterBatch9Test {

    @Mock
    private FlowableEngineService flowableEngineService;

    @InjectMocks
    private FlowableEngineGatewayAdapter adapter;

    @Test
    @DisplayName("startProcessInstanceWithResult：三参原样转交，实例投影只收敛 id")
    void 启动实例投影收敛() {
        ProcessInstance pi = mock(ProcessInstance.class);
        when(pi.getId()).thenReturn("pi-1");
        Map<String, Object> vars = Map.of("starter", "guest");
        when(flowableEngineService.startProcessInstance("k1", "bk", vars)).thenReturn(pi);

        EngineProcessInstance r = adapter.startProcessInstanceWithResult("k1", "bk", vars);

        assertThat(r).isNotNull();
        assertThat(r.id()).isEqualTo("pi-1");
        verify(flowableEngineService).startProcessInstance("k1", "bk", vars);
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("startProcessInstanceWithResult：引擎返回 null 时投影为 null；异常不吞原样上抛")
    void 启动实例null与异常语义() {
        when(flowableEngineService.startProcessInstance("k1", null, null)).thenReturn(null);
        assertThat(adapter.startProcessInstanceWithResult("k1", null, null)).isNull();

        when(flowableEngineService.startProcessInstance("k2", null, null))
                .thenThrow(new RuntimeException("engine down"));
        assertThatThrownBy(() -> adapter.startProcessInstanceWithResult("k2", null, null))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("engine down");
    }

    @Test
    @DisplayName("deployEditorResource：五参原样转交，Deployment→deploymentId 收敛")
    void 编辑器部署薄委托() {
        Deployment deployment = mock(Deployment.class);
        when(deployment.getId()).thenReturn("dep-1");
        when(flowableEngineService.deployEditorResource("财务报销", "finance", "7", "5.bpmn20.xml", "<xml/>"))
                .thenReturn(deployment);

        assertThat(adapter.deployEditorResource("财务报销", "finance", "7", "5.bpmn20.xml", "<xml/>"))
                .isEqualTo("dep-1");
        verify(flowableEngineService).deployEditorResource("财务报销", "finance", "7", "5.bpmn20.xml", "<xml/>");
        verifyNoMoreInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("findLatestDefinitionByDeploymentId：key/version 投影，查不到返回 null")
    void 最新定义投影收敛() {
        ProcessDefinition pd = mock(ProcessDefinition.class);
        when(pd.getKey()).thenReturn("finance");
        when(pd.getVersion()).thenReturn(3);
        when(flowableEngineService.getLatestProcessDefinitionByDeploymentId("dep-1")).thenReturn(pd);

        EngineDeployedDefinition r = adapter.findLatestDefinitionByDeploymentId("dep-1");

        assertThat(r).isNotNull();
        assertThat(r.key()).isEqualTo("finance");
        assertThat(r.version()).isEqualTo(3);
        verify(flowableEngineService).getLatestProcessDefinitionByDeploymentId("dep-1");

        when(flowableEngineService.getLatestProcessDefinitionByDeploymentId("none")).thenReturn(null);
        assertThat(adapter.findLatestDefinitionByDeploymentId("none")).isNull();
    }
}