package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link WorkflowModelRepositoryAdapter} 第八批新增方法委托契约
 * （ModelApplicationService 注入端口化）。
 *
 * <p>锁住：findAllModels 走 selectAllModels（无 LIMIT，与 findAll 的 selectAll LIMIT 2000
 * 刻意不同）、kb_set 读写 null 语义、saveWorkNameExpression 五参透传、
 * updateModelExternalUse 定向更新透传。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WorkflowModelRepositoryAdapter 委托契约（第八批）")
@Tag("dev")
class WorkflowModelRepositoryAdapterBatch8Test {

    @Mock
    private WorkflowModelMapper workflowModelMapper;

    @InjectMocks
    private WorkflowModelRepositoryAdapter adapter;

    @Test
    @DisplayName("findAllModels：走 selectAllModels 而非 selectAll，逐字段转领域模型")
    void 全量模型无LIMIT口径() {
        WorkflowModelPO po = new WorkflowModelPO();
        po.setId(5L);
        po.setModelKey("leaveProcess");
        po.setModelName("请假流程");
        po.setStatus("draft");
        po.setDelFlag(0);
        when(workflowModelMapper.selectAllModels()).thenReturn(List.of(po));

        List<WorkflowModel> result = adapter.findAllModels();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(5L);
        assertThat(result.get(0).getModelKey()).isEqualTo("leaveProcess");
        assertThat(result.get(0).getModelName()).isEqualTo("请假流程");
        assertThat(result.get(0).getStatus()).isEqualTo("draft");
        verify(workflowModelMapper).selectAllModels();
        verifyNoMoreInteractions(workflowModelMapper);
    }

    @Test
    @DisplayName("findFlowKbSet：单参原样转交，无配置返回 null 不做空串兜底")
    void 看板配置读null语义() {
        when(workflowModelMapper.getFlowKbSet("5")).thenReturn("{\"option\":true}");
        assertThat(adapter.findFlowKbSet("5")).isEqualTo("{\"option\":true}");
        when(workflowModelMapper.getFlowKbSet("6")).thenReturn(null);
        assertThat(adapter.findFlowKbSet("6")).isNull();
    }

    @Test
    @DisplayName("updateFlowKbSet：两参原样转交，0 行不做加工，异常不吞")
    void 看板配置写薄委托() {
        when(workflowModelMapper.updateFlowKbSet("5", "{}")).thenReturn(1);
        assertThat(adapter.updateFlowKbSet("5", "{}")).isEqualTo(1);
        when(workflowModelMapper.updateFlowKbSet("6", "{}")).thenReturn(0);
        assertThat(adapter.updateFlowKbSet("6", "{}")).isZero();
        when(workflowModelMapper.updateFlowKbSet("7", "{}")).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> adapter.updateFlowKbSet("7", "{}"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    @DisplayName("saveWorkNameExpression：五参原样转交 XML SQL，返回值不做加工")
    void 工作名称表达式五参透传() {
        when(workflowModelMapper.saveWorkNameExpression("5", 200, 6, "expr", 0)).thenReturn(1);
        assertThat(adapter.saveWorkNameExpression("5", 200, 6, "expr", 0)).isEqualTo(1);
        verify(workflowModelMapper).saveWorkNameExpression("5", 200, 6, "expr", 0);
    }

    @Test
    @DisplayName("updateModelExternalUse：两参原样转交定向更新 SQL")
    void 外部使用定向更新透传() {
        when(workflowModelMapper.updateModelExternalUse(5L, "1")).thenReturn(1);
        assertThat(adapter.updateModelExternalUse(5L, "1")).isEqualTo(1);
        verify(workflowModelMapper).updateModelExternalUse(5L, "1");
        verifyNoMoreInteractions(workflowModelMapper);
    }
}