package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.model.definition.ProcDef;
import org.flowengine.workflow.domain.repository.ProcDefRepository;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessDefineApplicationService#publish} 行为锁定测试（AD-002 第十一批端口化先行）。
 *
 * <p>端口化前锁住现状：定义不存在/已删除文案（「流程定义不存在」）、
 * deployProcess 四参原顺序透传（procDefKey/modelEditorJson/modelSvgXml/version，历史口径不动）、
 * BPMN 校验异常翻译文案、非校验异常「发布失败: {msg}」与 null 消息「发布失败: 未知错误」、
 * 成功后 status=1/updateBy/updateTime 与 update 落库、失败不落库。
 * 端口化只允许把 FlowableEngineService 换成 FlowableEngineGateway.deployProcess
 * （同一四参重载薄委托，返回值本调用点不消费），断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessDefineApplicationService 发布行为锁定")
@Tag("dev")
class ProcessDefineApplicationServicePublishBehaviorLockTest {

    private static final Long ID = 9L;
    private static final String USER_ID = "1001";

    @Mock
    private ProcDefRepository procDefRepository;
    @Mock
    private FlowableEngineService flowableEngineService;

    @InjectMocks
    private ProcessDefineApplicationService service;

    private static ProcDef procDef() {
        ProcDef po = new ProcDef();
        po.setId(ID);
        po.setProcDefKey("pkey");
        po.setModelEditorJson("{\"editor\":1}");
        po.setModelSvgXml("<svg/>");
        po.setVersion(3);
        po.setDelFlag(0);
        po.setStatus(0);
        return po;
    }

    @Test
    @DisplayName("publish：定义不存在或已删除抛「流程定义不存在」，不部署")
    void publish定义不存在文案() {
        when(procDefRepository.findById(ID)).thenReturn(null);
        assertThatThrownBy(() -> service.publish(ID, USER_ID))
                .hasMessage("流程定义不存在");

        ProcDef deleted = procDef();
        deleted.setDelFlag(1);
        when(procDefRepository.findById(ID)).thenReturn(deleted);
        assertThatThrownBy(() -> service.publish(ID, USER_ID))
                .hasMessage("流程定义不存在");

        verify(flowableEngineService, never()).deployProcess(anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("publish：deployProcess 四参按原顺序透传（历史口径 modelEditorJson/modelSvgXml 不动）")
    void publish部署四参原顺序透传() {
        ProcDef po = procDef();
        when(procDefRepository.findById(ID)).thenReturn(po);

        service.publish(ID, USER_ID);

        verify(flowableEngineService).deployProcess("pkey", "{\"editor\":1}", "<svg/>", 3);
    }

    @Test
    @DisplayName("publish：成功后 status=1、updateBy=操作人、updateTime 非空并落库")
    void publish成功落库字段() {
        ProcDef po = procDef();
        when(procDefRepository.findById(ID)).thenReturn(po);

        service.publish(ID, USER_ID);

        assertThat(po.getStatus()).isEqualTo(1);
        assertThat(po.getUpdateBy()).isEqualTo(USER_ID);
        assertThat(po.getUpdateTime()).isNotNull();
        verify(procDefRepository).update(po);
    }

    @Test
    @DisplayName("publish：BPMN 校验异常翻译为中文文案，不落库")
    void publish校验异常翻译文案() {
        ProcDef po = procDef();
        when(procDefRepository.findById(ID)).thenReturn(po);
        org.mockito.Mockito.doThrow(new RuntimeException(
                        "Errors while parsing: [Validation set: 'x' | Problem: 'flowable-no-start-event']"))
                .when(flowableEngineService).deployProcess(anyString(), anyString(), anyString(), any());

        assertThatThrownBy(() -> service.publish(ID, USER_ID))
                .hasMessage("流程必须包含一个开始事件，请添加开始节点后重试");
        verify(procDefRepository, never()).update(any(ProcDef.class));
    }

    @Test
    @DisplayName("publish：非校验异常「发布失败: {msg}」，null 消息「发布失败: 未知错误」")
    void publish非校验异常兜底文案() {
        ProcDef po = procDef();
        when(procDefRepository.findById(ID)).thenReturn(po);
        org.mockito.Mockito.doThrow(new RuntimeException("network down"))
                .when(flowableEngineService).deployProcess(anyString(), anyString(), anyString(), any());

        assertThatThrownBy(() -> service.publish(ID, USER_ID))
                .hasMessage("发布失败: network down");

        org.mockito.Mockito.doThrow(new RuntimeException((String) null))
                .when(flowableEngineService).deployProcess(anyString(), anyString(), anyString(), any());
        assertThatThrownBy(() -> service.publish(ID, USER_ID))
                .hasMessage("发布失败: 未知错误");

        verify(procDefRepository, never()).update(any(ProcDef.class));
    }
}