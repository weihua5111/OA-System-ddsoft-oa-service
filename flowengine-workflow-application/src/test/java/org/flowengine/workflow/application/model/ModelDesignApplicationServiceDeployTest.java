package org.flowengine.workflow.application.model;

import org.flowengine.workflow.application.model.util.BpmnValidationExceptionTranslator;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ModelDesignApplicationService#deploy(Long)} 在切换到领域端口后的行为规约测试。
 *
 * <p><b>这是 A0-2 第 1 批「FlowableEngineService 去 infrastructure 化」的行为基线</b>：
 * 改造前本方法通过 {@code flowableEngineService.deployProcess(...)} 直接调基础设施，
 * 改造后改为面向 {@link FlowableEngineGateway} 端口。
 * <b>断言语义一个都没改</b>——只把 mock 对象从基础设施实现换成领域端口，
 * 因为被验证的业务行为（部署成功后置 published、版本号自增、异常翻译）一个字节都没变。
 *
 * <p>不启动 Spring：仓储与端口全 mock，不启动容器也不连库。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ModelDesignApplicationService 部署行为（切端口后）")
@Tag("dev")
class ModelDesignApplicationServiceDeployTest {

    private static final Long MODEL_ID = 1001L;
    private static final String MODEL_KEY = "leaveProcess";
    private static final String MODEL_NAME = "请假流程";
    private static final String XML = "<?xml version=\"1.0\"?><definitions/>";
    private static final Integer VERSION = 3;
    private static final String DEPLOYMENT_ID = "2501";

    @Mock
    private WorkflowModelRepository workflowModelRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private FlowableEngineGateway flowableEngineGateway;

    @InjectMocks
    private ModelDesignApplicationService service;

    private static WorkflowModel existingModel() {
        return WorkflowModel.builder()
                .id(MODEL_ID)
                .modelKey(MODEL_KEY)
                .modelName(MODEL_NAME)
                .modelEditorJson(XML)
                .version(VERSION)
                .delFlag(0)
                .build();
    }

    @Test
    @DisplayName("部署成功：四个参数原样递给端口，返回端口给出的部署 ID")
    void should_delegate_all_arguments_and_return_deployment_id() {
        WorkflowModel model = existingModel();
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model));
        when(flowableEngineGateway.deployProcess(MODEL_KEY, MODEL_NAME, XML, VERSION))
                .thenReturn(DEPLOYMENT_ID);

        String deploymentId = service.deploy(MODEL_ID);

        assertThat(deploymentId).isEqualTo(DEPLOYMENT_ID);
        verify(flowableEngineGateway).deployProcess(MODEL_KEY, MODEL_NAME, XML, VERSION);
    }

    @Test
    @DisplayName("部署成功后：状态置 published 且版本号自增")
    void should_publish_and_bump_version_after_deploy() {
        WorkflowModel model = existingModel();
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model));
        when(flowableEngineGateway.deployProcess(anyString(), anyString(), anyString(), any()))
                .thenReturn(DEPLOYMENT_ID);

        service.deploy(MODEL_ID);

        assertThat(model.getStatus()).isEqualTo("published");
        assertThat(model.getVersion()).isEqualTo(VERSION + 1);
        verify(workflowModelRepository).update(model);
    }

    @Test
    @DisplayName("部署成功但模型版本号为 null：版本号兜底为 1（沿用迁移前口径）")
    void should_fallback_version_to_one_when_null() {
        WorkflowModel model = WorkflowModel.builder()
                .id(MODEL_ID)
                .modelKey(MODEL_KEY)
                .modelName(MODEL_NAME)
                .modelEditorJson(XML)
                .version(null)
                .delFlag(0)
                .build();
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model));
        when(flowableEngineGateway.deployProcess(anyString(), anyString(), anyString(), any()))
                .thenReturn(DEPLOYMENT_ID);

        service.deploy(MODEL_ID);

        assertThat(model.getVersion()).isEqualTo(1);
    }

    @Test
    @DisplayName("模型不存在：抛业务异常且完全不碰端口")
    void should_reject_when_model_absent() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deploy(MODEL_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessageContaining("模型不存在");

        verify(flowableEngineGateway, never()).deployProcess(anyString(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("模型 XML 为空：抛业务异常且完全不碰端口")
    void should_reject_when_xml_blank() {
        WorkflowModel model = WorkflowModel.builder()
                .id(MODEL_ID)
                .modelKey(MODEL_KEY)
                .modelName(MODEL_NAME)
                .modelEditorJson("  ")
                .version(VERSION)
                .delFlag(0)
                .build();
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model));

        assertThatThrownBy(() -> service.deploy(MODEL_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessageContaining("模型XML为空");

        verify(flowableEngineGateway, never()).deployProcess(anyString(), anyString(), anyString(), any());
        verify(workflowModelRepository, never()).update(any());
    }

    @Test
    @DisplayName("端口抛 BPMN 校验异常：翻译成人话后抛业务异常，且不更新模型")
    void should_translate_bpmn_exception_from_port() {
        WorkflowModel model = existingModel();
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model));
        String rawMessage = "Errors while parsing: [Validation set: 'flowable-executable-process' "
                + "| Problem: 'flowable-exclusive-gateway-no-outgoing-seq-flow'] : invalid - "
                + "[Extra info : processDefinitionId = leaveProcess | id = gateway-1 "
                + "| activityName = 金额判断]";
        when(flowableEngineGateway.deployProcess(anyString(), anyString(), anyString(), any()))
                .thenThrow(new RuntimeException(rawMessage));

        assertThatThrownBy(() -> service.deploy(MODEL_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage(BpmnValidationExceptionTranslator.translate(rawMessage));

        verify(workflowModelRepository, never()).update(any());
    }

    @Test
    @DisplayName("端口抛未知异常：兜底成「部署失败: <原始消息>」，且不吞掉异常语义")
    void should_fallback_message_when_exception_unrecognised() {
        WorkflowModel model = existingModel();
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model));
        when(flowableEngineGateway.deployProcess(anyString(), anyString(), anyString(), any()))
                .thenThrow(new RuntimeException("database unavailable"));

        assertThatThrownBy(() -> service.deploy(MODEL_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessageContaining("部署失败")
                .hasMessageContaining("database unavailable");

        verify(workflowModelRepository, never()).update(any());
    }
}
