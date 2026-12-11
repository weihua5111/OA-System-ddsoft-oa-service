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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link WorkflowModelRepositoryAdapter} 第五批新增方法的委托契约测试
 * （ProcessDefinitionApplicationService 注入端口化）。
 *
 * <p>钉死薄委托：草稿计数/分页、含软删批量、主键批量四条查询参数原样透传，
 * PO→领域逐字段转换（含 dept/categoryId/latestVersion/delFlag/procVersion/externalUse
 * 这些列表组装与判优规则依赖的字段），null 列表返回空列表。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WorkflowModelRepositoryAdapter 委托契约（第五批）")
@Tag("dev")
class WorkflowModelRepositoryAdapterBatch5Test {

    private static final LocalDateTime CREATE_TIME = LocalDateTime.of(2026, 12, 1, 10, 0, 0);

    @Mock
    private WorkflowModelMapper workflowModelMapper;

    @InjectMocks
    private WorkflowModelRepositoryAdapter adapter;

    private static WorkflowModelPO po() {
        WorkflowModelPO po = new WorkflowModelPO();
        po.setId(10L);
        po.setModelKey("mk");
        po.setModelName("模型A");
        po.setStatus("published");
        po.setLatestVersion(true);
        po.setDelFlag(0);
        po.setProcVersion(2);
        po.setCategoryId(7L);
        po.setCreateTime(CREATE_TIME);
        po.setCreateBy("sys_user:1");
        po.setExternalUse(1);
        po.setDept("1,2");
        po.setDescription("描述");
        return po;
    }

    @Test
    @DisplayName("countDraftModels：三参原样转交，计数不加工")
    void countDraftModels薄委托() {
        Set<String> exclude = Set.of("mk-deployed");
        when(workflowModelMapper.countDraftModels("kw", 7L, exclude)).thenReturn(6L);

        assertThat(adapter.countDraftModels("kw", 7L, exclude)).isEqualTo(6L);

        verify(workflowModelMapper).countDraftModels("kw", 7L, exclude);
        verifyNoMoreInteractions(workflowModelMapper);
    }

    @Test
    @DisplayName("findDraftModelsPage：五参原样转交，PO→领域逐字段（列表组装依赖字段不丢）")
    void findDraftModelsPage薄委托与字段映射() {
        Set<String> exclude = Set.of("mk-deployed");
        when(workflowModelMapper.selectDraftModelsPage("kw", 7L, exclude, 0, 20)).thenReturn(List.of(po()));

        List<WorkflowModel> models = adapter.findDraftModelsPage("kw", 7L, exclude, 0, 20);

        assertThat(models).hasSize(1);
        WorkflowModel m = models.get(0);
        assertThat(m.getId()).isEqualTo(10L);
        assertThat(m.getModelKey()).isEqualTo("mk");
        assertThat(m.getModelName()).isEqualTo("模型A");
        assertThat(m.getStatus()).isEqualTo("published");
        assertThat(m.getLatestVersion()).isTrue();
        assertThat(m.getDelFlag()).isEqualTo(0);
        assertThat(m.getProcVersion()).isEqualTo(2);
        assertThat(m.getCategoryId()).isEqualTo(7L);
        assertThat(m.getCreateTime()).isEqualTo(CREATE_TIME);
        assertThat(m.getCreateBy()).isEqualTo("sys_user:1");
        assertThat(m.getExternalUse()).isEqualTo(1);
        assertThat(m.getDept()).isEqualTo("1,2");
        assertThat(m.getDescription()).isEqualTo("描述");
        verify(workflowModelMapper).selectDraftModelsPage("kw", 7L, exclude, 0, 20);
        verifyNoMoreInteractions(workflowModelMapper);
    }

    @Test
    @DisplayName("findDraftModelsPage：Mapper 返回 null 时返回空列表")
    void findDraftModelsPage_null返回空列表() {
        when(workflowModelMapper.selectDraftModelsPage(null, null, Set.of(), 0, 5000)).thenReturn(null);

        assertThat(adapter.findDraftModelsPage(null, null, Set.of(), 0, 5000)).isEmpty();
    }

    @Test
    @DisplayName("findByModelKeyIncludeDeletedBatch：集合原样转交（含软删行口径由 Mapper 承载）")
    void findByModelKeyIncludeDeletedBatch薄委托() {
        Set<String> keys = Set.of("mk");
        when(workflowModelMapper.selectByModelKeyIncludeDeletedBatch(keys)).thenReturn(List.of(po()));

        List<WorkflowModel> models = adapter.findByModelKeyIncludeDeletedBatch(keys);

        assertThat(models).hasSize(1);
        assertThat(models.get(0).getModelKey()).isEqualTo("mk");
        verify(workflowModelMapper).selectByModelKeyIncludeDeletedBatch(keys);
        verifyNoMoreInteractions(workflowModelMapper);
    }

    @Test
    @DisplayName("findByModelKeyIncludeDeletedBatch：Mapper 返回 null 时返回空列表")
    void findByModelKeyIncludeDeletedBatch_null返回空列表() {
        when(workflowModelMapper.selectByModelKeyIncludeDeletedBatch(Set.of("mk"))).thenReturn(null);

        assertThat(adapter.findByModelKeyIncludeDeletedBatch(Set.of("mk"))).isEmpty();
    }

    @Test
    @DisplayName("findByIds：selectBatchIds 集合原样转交，逐字段转换")
    void findByIds薄委托() {
        Set<Long> ids = Set.of(10L);
        when(workflowModelMapper.selectBatchIds(ids)).thenReturn(List.of(po()));

        List<WorkflowModel> models = adapter.findByIds(ids);

        assertThat(models).hasSize(1);
        assertThat(models.get(0).getDept()).isEqualTo("1,2");
        verify(workflowModelMapper).selectBatchIds(ids);
        verifyNoMoreInteractions(workflowModelMapper);
    }

    @Test
    @DisplayName("findByIds：Mapper 返回 null 时返回空列表")
    void findByIds_null返回空列表() {
        when(workflowModelMapper.selectBatchIds(Set.of(10L))).thenReturn(null);

        assertThat(adapter.findByIds(Set.of(10L))).isEmpty();
    }
}