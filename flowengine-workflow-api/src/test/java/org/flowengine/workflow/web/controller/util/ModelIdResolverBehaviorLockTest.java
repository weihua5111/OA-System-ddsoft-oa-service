package org.flowengine.workflow.web.controller.util;

import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * ModelIdResolver 行为锁定（wfapi1 重构前先写先绿，端口化后仅替换 mock 类型与桩名，断言一字不改）。
 *
 * <p>锁点：四条解析分支的命中顺序、null 语义、http 前缀跳过、
 * Flowable 查询异常时的 modelKey 兜底。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ModelIdResolver 解析分支行为锁定")
@Tag("dev")
class ModelIdResolverBehaviorLockTest {

    @Mock
    private FlowableEngineGateway flowableEngineService;
    @Mock
    private WorkflowModelRepository workflowModelRepository;

    private ModelIdResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new ModelIdResolver(flowableEngineService, workflowModelRepository);
    }

    private static WorkflowModel model(Long id) {
        WorkflowModel m = new WorkflowModel();
        m.setId(id);
        return m;
    }

    private void stubProcDefQuery(String procDefId, String deploymentId) {
        when(flowableEngineService.findDeploymentIdByProcessDefinitionId(procDefId)).thenReturn(deploymentId);
    }

    @Test
    @DisplayName("空输入直接返回 null，不触发任何查询")
    void 空输入返回null() {
        assertThat(resolver.resolve(null)).isNull();
        assertThat(resolver.resolve("  ")).isNull();
        verifyNoInteractions(flowableEngineService, workflowModelRepository);
    }

    @Test
    @DisplayName("纯数字命中 selectById 时原样返回，不走引擎反查")
    void 纯数字直接命中() {
        when(workflowModelRepository.findById(123L)).thenReturn(Optional.of(model(123L)));
        assertThat(resolver.resolve("123")).isEqualTo(123L);
        verify(flowableEngineService, never()).getDeploymentCategory(anyString());
    }

    @Test
    @DisplayName("纯数字未命中时按 deploymentId 反查 category 再查 modelKey（含已删除）")
    void 纯数字未命中走deployment反查() {
        when(workflowModelRepository.findById(7503L)).thenReturn(Optional.empty());
        when(flowableEngineService.getDeploymentCategory("7503")).thenReturn("model_abc");
        when(workflowModelRepository.findByModelKeyIncludeDeleted("model_abc")).thenReturn(Optional.of(model(999L)));
        assertThat(resolver.resolve("7503")).isEqualTo(999L);
    }

    @Test
    @DisplayName("纯数字分支 category 为 http 前缀时跳过反查并返回 null（不落第 4 步兜底）")
    void 纯数字分支http前缀跳过() {
        when(workflowModelRepository.findById(7503L)).thenReturn(Optional.empty());
        when(flowableEngineService.getDeploymentCategory("7503")).thenReturn("http://x");
        assertThat(resolver.resolve("7503")).isNull();
        verify(workflowModelRepository, never()).findByModelKeyIncludeDeleted(anyString());
    }

    @Test
    @DisplayName("纯数字分支反查无模型时返回 null")
    void 纯数字分支反查无模型返回null() {
        when(workflowModelRepository.findById(7503L)).thenReturn(Optional.empty());
        when(flowableEngineService.getDeploymentCategory("7503")).thenReturn(null);
        assertThat(resolver.resolve("7503")).isNull();
    }

    @Test
    @DisplayName("procdefId 命中 Flowable 定义时用其 deploymentId 反查 category")
    void procdefId命中走deploymentId() {
        stubProcDefQuery("model_abc:1:2506", "7503");
        when(flowableEngineService.getDeploymentCategory("7503")).thenReturn("model_abc");
        when(workflowModelRepository.findByModelKeyIncludeDeleted("model_abc")).thenReturn(Optional.of(model(555L)));
        assertThat(resolver.resolve("model_abc:1:2506")).isEqualTo(555L);
    }

    @Test
    @DisplayName("procdefId 在 Flowable 不存在时直接按首段 modelKey 查（含已删除）")
    void procdefId不存在按modelKey兜底() {
        stubProcDefQuery("model_abc:1:2506", null);
        when(workflowModelRepository.findByModelKeyIncludeDeleted("model_abc")).thenReturn(Optional.of(model(556L)));
        assertThat(resolver.resolve("model_abc:1:2506")).isEqualTo(556L);
        verify(flowableEngineService, never()).getDeploymentCategory(anyString());
    }

    @Test
    @DisplayName("Flowable 查询抛异常时吞掉异常并按首段 modelKey 兜底")
    void procdef查询异常按modelKey兜底() {
        when(flowableEngineService.findDeploymentIdByProcessDefinitionId("model_abc:1:2506"))
                .thenThrow(new RuntimeException("engine down"));
        when(workflowModelRepository.findByModelKeyIncludeDeleted("model_abc")).thenReturn(Optional.of(model(557L)));
        assertThat(resolver.resolve("model_abc:1:2506")).isEqualTo(557L);
    }

    @Test
    @DisplayName("procdefId 不存在且首段 modelKey 也未命中时继续第 3/4 步兜底")
    void procdefId未命中继续后续兜底() {
        stubProcDefQuery("model_abc:1:2506", null);
        when(workflowModelRepository.findByModelKeyIncludeDeleted("model_abc")).thenReturn(Optional.empty());
        when(flowableEngineService.getDeploymentCategory("model_abc:1:2506")).thenReturn(null);
        when(workflowModelRepository.findByModelKeyIncludeDeleted("model_abc:1:2506")).thenReturn(Optional.empty());
        assertThat(resolver.resolve("model_abc:1:2506")).isNull();
    }

    @Test
    @DisplayName("非数字无冒号输入按 deploymentId 反查 category 命中模型")
    void 非数字输入走category反查() {
        when(flowableEngineService.getDeploymentCategory("dep-1")).thenReturn("model_xyz");
        when(workflowModelRepository.findByModelKeyIncludeDeleted("model_xyz")).thenReturn(Optional.of(model(777L)));
        assertThat(resolver.resolve("dep-1")).isEqualTo(777L);
    }

    @Test
    @DisplayName("category 反查未命中时第 4 步按输入本身当 modelKey 兜底")
    void 第4步按输入modelKey兜底() {
        when(flowableEngineService.getDeploymentCategory("model_xyz")).thenReturn(null);
        when(workflowModelRepository.findByModelKeyIncludeDeleted("model_xyz")).thenReturn(Optional.of(model(778L)));
        assertThat(resolver.resolve("model_xyz")).isEqualTo(778L);
    }

    @Test
    @DisplayName("全部路径未命中返回 null，输入两端空白被 trim")
    void 全路径未命中返回null() {
        lenient().when(flowableEngineService.getDeploymentCategory("model_none")).thenReturn(null);
        lenient().when(workflowModelRepository.findByModelKeyIncludeDeleted("model_none")).thenReturn(Optional.empty());
        assertThat(resolver.resolve("  model_none  ")).isNull();
    }
}