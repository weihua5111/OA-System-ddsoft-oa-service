package org.flowengine.workflow.application.model;

import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link FlowModelApplicationService#undeploy(Long)} 在切换到领域端口后的行为规约测试。
 *
 * <p><b>这是 A0-2 第 1 批「FlowableEngineService 去 infrastructure 化」的行为基线</b>：
 * 改造前本方法通过 {@code flowableEngineService.deleteProcessDefinitionByKey(...)} 直接调基础设施，
 * 改造后改为面向 {@link FlowableEngineGateway} 端口。
 * <b>断言语义一个都没改</b>——只把 mock 对象从基础设施实现换成领域端口。
 *
 * <p>被钉住的行为：前置校验（模型不存在 / 已删除）、Key 非空才调端口、
 * 引擎异常翻译成「存在运行中的流程实例」、成功后清空 bpmn_xml_hash。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FlowModelApplicationService 取消发布行为（切端口后）")
@Tag("dev")
class FlowModelApplicationServiceUndeployTest {

    private static final Long MODEL_ID = 1001L;
    private static final String MODEL_KEY = "leaveProcess";

    @Mock
    private WorkflowModelRepository workflowModelRepository;

    @Mock
    private FlowableEngineGateway flowableEngineGateway;

    @InjectMocks
    private FlowModelApplicationService service;

    private static WorkflowModel model(String modelKey, Integer delFlag) {
        return WorkflowModel.builder()
                .id(MODEL_ID)
                .modelKey(modelKey)
                .delFlag(delFlag)
                .build();
    }

    @Test
    @DisplayName("取消发布成功：modelKey 原样递给端口，并清空 bpmn_xml_hash")
    void should_undeploy_via_port_and_clear_hash() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model(MODEL_KEY, 0)));

        service.undeploy(MODEL_ID);

        verify(flowableEngineGateway).undeployProcess(MODEL_KEY);
        verify(workflowModelRepository).clearBpmnXmlHash(MODEL_ID);
    }

    @Test
    @DisplayName("modelKey 为空白：跳过端口调用，但仍然清空 bpmn_xml_hash")
    void should_skip_port_when_model_key_blank_but_still_clear_hash() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model("   ", 0)));

        service.undeploy(MODEL_ID);

        verify(flowableEngineGateway, never()).undeployProcess(anyString());
        verify(workflowModelRepository).clearBpmnXmlHash(MODEL_ID);
    }

    @Test
    @DisplayName("modelKey 为 null：跳过端口调用，但仍然清空 bpmn_xml_hash")
    void should_skip_port_when_model_key_null_but_still_clear_hash() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model(null, 0)));

        service.undeploy(MODEL_ID);

        verify(flowableEngineGateway, never()).undeployProcess(any());
        verify(workflowModelRepository).clearBpmnXmlHash(MODEL_ID);
    }

    @Test
    @DisplayName("模型不存在：抛业务异常且完全不碰端口")
    void should_reject_when_model_absent() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.undeploy(MODEL_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessageContaining("模型不存在");

        verify(flowableEngineGateway, never()).undeployProcess(anyString());
        verify(workflowModelRepository, never()).clearBpmnXmlHash(any());
    }

    @Test
    @DisplayName("模型已删除：抛业务异常且完全不碰端口")
    void should_reject_when_model_already_deleted() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model(MODEL_KEY, 1)));

        assertThatThrownBy(() -> service.undeploy(MODEL_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessageContaining("模型已删除");

        verify(flowableEngineGateway, never()).undeployProcess(anyString());
        verify(workflowModelRepository, never()).clearBpmnXmlHash(any());
    }

    @Test
    @DisplayName("端口抛异常（存在运行中实例）：翻译成业务异常，且不清空哈希")
    void should_translate_port_exception_into_business_exception() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(model(MODEL_KEY, 0)));
        doThrow(new RuntimeException("proc is running")).when(flowableEngineGateway).undeployProcess(MODEL_KEY);

        assertThatThrownBy(() -> service.undeploy(MODEL_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessageContaining("存在运行中的流程实例，无法取消发布")
                .hasMessageContaining("proc is running");

        verify(workflowModelRepository, never()).clearBpmnXmlHash(any());
    }
}
