package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.event.ProcessVersionPublishedEvent;
import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.FormDesignRepository;
import org.flowengine.workflow.domain.repository.ProcessAuthorityRepository;
import org.flowengine.workflow.domain.repository.ProcessDefinitionVersionRepository;
import org.flowengine.workflow.domain.repository.StepDefinitionRepository;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.domain.repository.TimingSubmitRuleRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowable.engine.repository.Deployment;
import cn.hutool.extra.spring.SpringUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessVersionApplicationService#publish} 行为锁定测试（AD-002 第十一批端口化先行）。
 *
 * <p>端口化前锁住现状：modelKey/模型存在性/BPMN 为空三段校验文案、
 * newVersion=max+1（null/0 归一为 1）、deployProcess 四参口径（modelName 为空回退 modelKey）、
 * 部署异常「Flowable 部署失败: {msg}」且 cause 原样、deploymentId 取 Deployment.getId()、
 * 快照落库字段（modelKey/version/name/deploymentId/publishedBy）、事件发布字段、
 * 事件发布失败不影响主流程。端口化只允许把 FlowableEngineService.deployProcess 换成
 * FlowableEngineGateway.deployProcess（同一四参重载薄委托，端口直接返回 deploymentId），
 * 断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessVersionApplicationService 发布行为锁定")
@Tag("dev")
class ProcessVersionApplicationServicePublishBehaviorLockTest {

    private static final String MODEL_KEY = "model_abc";
    private static final String OPERATOR = "1001";

    /**
     * JsonUtils 的静态 ObjectMapper 经 SpringUtils.getBean 初始化，纯 Mockito 环境无 Spring 上下文。
     * 在首次触发 JsonUtils 类初始化前临时 mock SpringUtil.getBean 递一个真实 ObjectMapper，
     * 类初始化完成后静态字段已持有实例，后续序列化不再依赖 Spring（与 TaskNextStepServiceBehaviorLockTest
     * 的 mockStatic(SpringUtil) 先例同口径）。
     */
    @BeforeAll
    static void initJsonUtils() throws Exception {
        try (MockedStatic<SpringUtil> spring = org.mockito.Mockito.mockStatic(SpringUtil.class)) {
            spring.when(() -> SpringUtil.getBean(ObjectMapper.class)).thenReturn(new ObjectMapper());
            Class.forName("org.flowengine.common.json.utils.JsonUtils");
        }
    }

    @Mock
    private ProcessDefinitionVersionRepository processDefinitionVersionRepository;
    @Mock
    private WorkflowModelRepository workflowModelRepository;
    @Mock
    private StepSettingRepository stepSettingLegacyRepository;
    @Mock
    private StepDefinitionRepository stepDefinitionRepository;
    @Mock
    private ProcessAuthorityRepository processAuthorityRepository;
    @Mock
    private TimingSubmitRuleRepository timingSubmitRuleRepository;
    @Mock
    private FlowableEngineService flowableEngineService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private FormDesignRepository formDesignRepository;

    @InjectMocks
    private ProcessVersionApplicationService service;

    private static WorkflowModel model() {
        return WorkflowModel.builder()
                .id(9L)
                .modelKey(MODEL_KEY)
                .modelName("请假模型")
                .procVersion(3)
                .bpmnXml("<bpmn/>")
                .build();
    }

    private void stubEmptyConfigs() {
        when(stepSettingLegacyRepository.listByModelVersion(anyString(), any())).thenReturn(List.of());
        when(stepDefinitionRepository.findByModelKey(anyString())).thenReturn(List.of());
        when(processAuthorityRepository.findByModelKey(anyString())).thenReturn(List.of());
        when(timingSubmitRuleRepository.findByModelKey(anyString(), any())).thenReturn(List.of());
    }

    private void stubDeployReturns(String deploymentId) {
        Deployment deployment = org.mockito.Mockito.mock(Deployment.class);
        when(deployment.getId()).thenReturn(deploymentId);
        when(flowableEngineService.deployProcess(anyString(), anyString(), anyString(), any()))
                .thenReturn(deployment);
    }

    private void stubSaveAssignsId(Long id) {
        when(processDefinitionVersionRepository.save(any(ProcessDefinitionVersion.class)))
                .thenAnswer(invocation -> {
                    ProcessDefinitionVersion v = invocation.getArgument(0);
                    v.setId(id);
                    return v;
                });
    }

    @Test
    @DisplayName("publish：modelKey 空抛「流程模型 key 不能为空」")
    void publish模型key校验文案() {
        assertThatThrownBy(() -> service.publish(null, OPERATOR))
                .hasMessage("流程模型 key 不能为空");
        assertThatThrownBy(() -> service.publish(" ", OPERATOR))
                .hasMessage("流程模型 key 不能为空");
    }

    @Test
    @DisplayName("publish：模型不存在抛「流程模型不存在: {modelKey}」")
    void publish模型不存在文案() {
        when(workflowModelRepository.findByModelKey(MODEL_KEY)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.publish(MODEL_KEY, OPERATOR))
                .hasMessage("流程模型不存在: " + MODEL_KEY);
    }

    @Test
    @DisplayName("publish：BPMN XML 为空抛「流程模型的 BPMN XML 为空，无法发布: {modelKey}」")
    void publishBPMN为空文案() {
        WorkflowModel model = model();
        model.setBpmnXml(" ");
        when(workflowModelRepository.findByModelKey(MODEL_KEY)).thenReturn(Optional.of(model));

        assertThatThrownBy(() -> service.publish(MODEL_KEY, OPERATOR))
                .hasMessage("流程模型的 BPMN XML 为空，无法发布: " + MODEL_KEY);
    }

    @Test
    @DisplayName("publish：newVersion=max+1，max 为 null/0 时归一为 1")
    void publish版本号归一口径() {
        when(workflowModelRepository.findByModelKey(MODEL_KEY)).thenReturn(Optional.of(model()));
        stubEmptyConfigs();
        stubDeployReturns("dep-1");
        stubSaveAssignsId(99L);

        when(processDefinitionVersionRepository.findMaxVersionByKey(MODEL_KEY)).thenReturn(null);
        service.publish(MODEL_KEY, OPERATOR);
        verify(flowableEngineService).deployProcess(eq(MODEL_KEY), eq("请假模型"), eq("<bpmn/>"), eq(1));

        when(processDefinitionVersionRepository.findMaxVersionByKey(MODEL_KEY)).thenReturn(0);
        service.publish(MODEL_KEY, OPERATOR);
        verify(flowableEngineService, org.mockito.Mockito.times(2))
                .deployProcess(eq(MODEL_KEY), eq("请假模型"), eq("<bpmn/>"), eq(1));

        when(processDefinitionVersionRepository.findMaxVersionByKey(MODEL_KEY)).thenReturn(5);
        service.publish(MODEL_KEY, OPERATOR);
        verify(flowableEngineService).deployProcess(eq(MODEL_KEY), eq("请假模型"), eq("<bpmn/>"), eq(6));
    }

    @Test
    @DisplayName("publish：modelName 为空时部署名回退 modelKey，快照 name 保持 null")
    void publish模型名回退口径() {
        WorkflowModel model = model();
        model.setModelName(null);
        when(workflowModelRepository.findByModelKey(MODEL_KEY)).thenReturn(Optional.of(model));
        stubEmptyConfigs();
        stubDeployReturns("dep-1");
        stubSaveAssignsId(99L);
        when(processDefinitionVersionRepository.findMaxVersionByKey(MODEL_KEY)).thenReturn(null);

        service.publish(MODEL_KEY, OPERATOR);

        verify(flowableEngineService).deployProcess(eq(MODEL_KEY), eq(MODEL_KEY), eq("<bpmn/>"), eq(1));
        ArgumentCaptor<ProcessDefinitionVersion> captor = ArgumentCaptor.forClass(ProcessDefinitionVersion.class);
        verify(processDefinitionVersionRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isNull();
    }

    @Test
    @DisplayName("publish：部署异常抛「Flowable 部署失败: {msg}」且 cause 原样，不落库不发事件")
    void publish部署异常文案与cause() {
        when(workflowModelRepository.findByModelKey(MODEL_KEY)).thenReturn(Optional.of(model()));
        stubEmptyConfigs();
        when(processDefinitionVersionRepository.findMaxVersionByKey(MODEL_KEY)).thenReturn(null);
        RuntimeException boom = new RuntimeException("engine down");
        when(flowableEngineService.deployProcess(anyString(), anyString(), anyString(), any()))
                .thenThrow(boom);

        assertThatThrownBy(() -> service.publish(MODEL_KEY, OPERATOR))
                .hasMessage("Flowable 部署失败: engine down")
                .hasCause(boom);
        verify(processDefinitionVersionRepository, never()).save(any(ProcessDefinitionVersion.class));
        verify(eventPublisher, never()).publishEvent(any(ProcessVersionPublishedEvent.class));
    }

    @Test
    @DisplayName("publish：成功快照字段与事件字段逐字落位，返回版本主键")
    void publish成功快照与事件字段() {
        when(workflowModelRepository.findByModelKey(MODEL_KEY)).thenReturn(Optional.of(model()));
        stubEmptyConfigs();
        stubDeployReturns("dep-1");
        stubSaveAssignsId(99L);
        when(processDefinitionVersionRepository.findMaxVersionByKey(MODEL_KEY)).thenReturn(5);

        Long versionDbId = service.publish(MODEL_KEY, OPERATOR);

        assertThat(versionDbId).isEqualTo(99L);
        ArgumentCaptor<ProcessDefinitionVersion> captor = ArgumentCaptor.forClass(ProcessDefinitionVersion.class);
        verify(processDefinitionVersionRepository).save(captor.capture());
        ProcessDefinitionVersion saved = captor.getValue();
        assertThat(saved.getModelId()).isEqualTo(9L);
        assertThat(saved.getModelKey()).isEqualTo(MODEL_KEY);
        assertThat(saved.getVersion()).isEqualTo(6);
        assertThat(saved.getName()).isEqualTo("请假模型");
        assertThat(saved.getDeploymentId()).isEqualTo("dep-1");
        assertThat(saved.getBpmnXmlSnapshot()).isEqualTo("<bpmn/>");
        assertThat(saved.getPublishedBy()).isEqualTo(OPERATOR);
        assertThat(saved.getDelFlag()).isEqualTo(0);
        assertThat(saved.getInstanceCount()).isEqualTo(0);
        assertThat(saved.getSnapshotHash()).isNotBlank();

        ArgumentCaptor<ProcessVersionPublishedEvent> eventCaptor =
                ArgumentCaptor.forClass(ProcessVersionPublishedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        ProcessVersionPublishedEvent event = eventCaptor.getValue();
        assertThat(event.getModelKey()).isEqualTo(MODEL_KEY);
        assertThat(event.getVersion()).isEqualTo(6);
        assertThat(event.getVersionDbId()).isEqualTo(99L);
        assertThat(event.getSnapshotHash()).isEqualTo(saved.getSnapshotHash());
        assertThat(event.getOperatorId()).isEqualTo(OPERATOR);
    }

    @Test
    @DisplayName("publish：事件发布失败不影响主流程，仍返回版本主键")
    void publish事件失败不影响主流程() {
        when(workflowModelRepository.findByModelKey(MODEL_KEY)).thenReturn(Optional.of(model()));
        stubEmptyConfigs();
        stubDeployReturns("dep-1");
        stubSaveAssignsId(99L);
        when(processDefinitionVersionRepository.findMaxVersionByKey(MODEL_KEY)).thenReturn(null);
        doThrow(new RuntimeException("event bus down"))
                .when(eventPublisher).publishEvent(any(ProcessVersionPublishedEvent.class));

        assertThat(service.publish(MODEL_KEY, OPERATOR)).isEqualTo(99L);
    }
}