package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.ProcessInstanceDraft;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceDraftRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link AutomationRouteService} 行为锁定测试（AD-002 第十二批端口化）。
 *
 * <p>端口化前以 Mapper 为边界先写先绿，端口化后仅把 mock 边界换成
 * ProcessInstanceDraftRepository/InstInfoRepository 端口，断言逐字不动：
 * instId/currentStepId 为 null 或无配置/非数组/求值异常 → decide 返回 null（按默认流程）；
 * 空条件行跳过；EQ/GTE/BETWEEN 数值与字符串双口径；左值空 → 条件不满足；
 * valType 非 fixedVal/formComponent → 条件按不满足处理；resultFalse.isErrorMsg=true →
 * 拦截并优先取首个失败条件 errorMsg，否则「不满足步骤自动化条件，禁止提交」；
 * submitType nextStep/ccUser/noticeUser/startPro/未知分派；一次求值草稿表只读一次（缓存口径）；
 * sendNotice 标题取实例 name 兜底 instId、逐人发送、空白 userId 跳过、单人异常吞掉。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AutomationRouteService 行为锁定")
@Tag("dev")
class AutomationRouteServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "step-001";

    @Mock
    private StepSettingDocLocator stepSettingDocLocator;
    @Mock
    private ProcessInstanceDraftRepository processInstanceDraftRepository;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private NotificationApplicationService notificationApplicationService;

    private AutomationRouteService service;

    private AutomationRouteService service() {
        if (service == null) {
            service = new AutomationRouteService(stepSettingDocLocator, new ObjectMapper(),
                    processInstanceDraftRepository, instInfoRepository, notificationApplicationService);
        }
        return service;
    }

    private void stubConfig(String automationJson) {
        when(stepSettingDocLocator.getConfigJson(INST_ID, STEP_ID, "automationConfig"))
                .thenReturn(automationJson);
    }

    private void stubForm(String fieldId, String value) {
        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any())).thenReturn(List.of(draftWith(fieldId, value)));
    }

    private static ProcessInstanceDraft draftWith(String fieldId, String value) {
        ProcessInstanceDraft po = ProcessInstanceDraft.builder().build();
        StringBuilder json = new StringBuilder("{");
        json.append('"').append(fieldId).append("\":\"").append(value).append("\"}");
        po.setFormData(json.toString());
        return po;
    }

    private static String router(String condJson, String trueJson, String falseJson) {
        return "{\"processRouterInitConfig\":[{\"conditionList\":[" + condJson + "]"
                + (trueJson == null ? "" : ",\"resultTrue\":" + trueJson)
                + (falseJson == null ? "" : ",\"resultFalse\":" + falseJson) + "}]}";
    }

    @Test
    @DisplayName("入参为 null / 无配置 / 非数组：decide 返回 null 且不读草稿")
    void 空入参按默认流程() {
        assertThat(service().decide(null, STEP_ID)).isNull();
        assertThat(service().decide(INST_ID, null)).isNull();
        verifyNoInteractions(stepSettingDocLocator, processInstanceDraftRepository);

        stubConfig(null);
        assertThat(service().decide(INST_ID, STEP_ID)).isNull();
        stubConfig("{\"other\":1}");
        assertThat(service().decide(INST_ID, STEP_ID)).isNull();
        verifyNoInteractions(processInstanceDraftRepository);
    }

    @Test
    @DisplayName("配置读取异常被吞掉：按默认流程返回 null")
    void 配置异常吞掉() {
        when(stepSettingDocLocator.getConfigJson(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("boom"));
        assertThat(service().decide(INST_ID, STEP_ID)).isNull();
    }

    @Test
    @DisplayName("GTE 数值口径：条件全真走 resultTrue.nextStep；草稿表一次求值只读一次")
    void 条件全真定向下一步() {
        stubForm("amt", "100");
        stubConfig(router("{\"formFieldId\":\"amt\",\"operator\":\"GTE\",\"valType\":\"fixedVal\",\"fixedValOne\":\"50\"}",
                "{\"submitType\":\"nextStep\",\"nextStepId\":\" n2 \"}", null));

        var d = service().decide(INST_ID, STEP_ID);

        assertThat(d).isNotNull();
        assertThat(d.nextStepId).isEqualTo("n2");
        assertThat(d.blockSubmit).isFalse();
        verify(processInstanceDraftRepository, times(1)).findByBusinessKeyIgnoreTenant(any());
    }

    @Test
    @DisplayName("左值未填：条件不满足；resultFalse 未配 isErrorMsg → 按默认 nextStep 分派且 nextStepId=null")
    void 左值空条件不满足() {
        stubForm("amt", "");
        stubConfig(router("{\"formFieldId\":\"amt\",\"operator\":\"EQ\",\"valType\":\"fixedVal\",\"fixedValOne\":\"1\"}",
                null, "{}"));

        var d = service().decide(INST_ID, STEP_ID);

        assertThat(d).isNotNull();
        assertThat(d.blockSubmit).isFalse();
        assertThat(d.nextStepId).isNull();
    }

    @Test
    @DisplayName("条件不满足且 isErrorMsg=true：优先首个失败条件 errorMsg；缺省用固定文案")
    void 拦截文案口径() {
        stubForm("amt", "1");
        stubConfig(router("{\"formFieldId\":\"amt\",\"operator\":\"EQ\",\"valType\":\"fixedVal\",\"fixedValOne\":\"2\",\"errorMsg\":\"金额不符\"}",
                null, "{\"isErrorMsg\":true}"));
        assertThat(service().decide(INST_ID, STEP_ID).blockSubmit).isTrue();
        assertThat(service().decide(INST_ID, STEP_ID).errorMsg).isEqualTo("金额不符");

        stubConfig(router("{\"formFieldId\":\"amt\",\"operator\":\"EQ\",\"valType\":\"fixedVal\",\"fixedValOne\":\"2\"}",
                null, "{\"isErrorMsg\":true}"));
        assertThat(service().decide(INST_ID, STEP_ID).errorMsg)
                .isEqualTo("不满足步骤自动化条件，禁止提交");
    }

    @Test
    @DisplayName("valType=formComponent：右值取另一字段；未知 valType（cellVal）按不满足处理")
    void 右侧取字段与未知valType() {
        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any())).thenReturn(Arrays.asList(
                draftWith("amt", "5"), draftWith("cap", "10")));
        stubConfig(router("{\"formFieldId\":\"amt\",\"operator\":\"LTE\",\"valType\":\"formComponent\",\"stepIdOne\":\"step-001\",\"formFieldIdOne\":\"cap\"}",
                "{\"submitType\":\"ccUser\",\"ccUserId\":\" u9 \"}", "{\"isErrorMsg\":false}"));
        var d = service().decide(INST_ID, STEP_ID);
        assertThat(d.ccUserIds).isEqualTo("u9");

        stubConfig(router("{\"formFieldId\":\"amt\",\"operator\":\"EQ\",\"valType\":\"cellVal\",\"fixedValOne\":\"5\"}",
                "{\"submitType\":\"nextStep\",\"nextStepId\":\"n\"}", "{}"));
        d = service().decide(INST_ID, STEP_ID);
        assertThat(d.nextStepId).isNull();
    }

    @Test
    @DisplayName("submitType=startPro/未知：仅记 WARN，决策字段保持 null")
    void 暂不支持分派() {
        stubForm("amt", "5");
        stubConfig(router("{\"formFieldId\":\"amt\",\"operator\":\"EQ\",\"valType\":\"fixedVal\",\"fixedValOne\":\"5\"}",
                "{\"submitType\":\"startPro\"}", null));
        var d = service().decide(INST_ID, STEP_ID);
        assertThat(d.noticeUserIds).isNull();
        assertThat(d.nextStepId).isNull();
        assertThat(d.blockSubmit).isFalse();
    }

    @Test
    @DisplayName("BETWEEN 字符串口径：非数字时按字典序闭区间")
    void between字符串口径() {
        stubForm("code", "m");
        stubConfig(router("{\"formFieldId\":\"code\",\"operator\":\"BETWEEN\",\"valType\":\"fixedVal\",\"fixedValOne\":\"a\",\"fixedValTwo\":\"z\"}",
                "{\"submitType\":\"noticeUser\",\"noticeUserId\":\"u1,u2\"}", null));
        var d = service().decide(INST_ID, STEP_ID);
        assertThat(d.noticeUserIds).isEqualTo("u1,u2");
    }

    @Test
    @DisplayName("sendNotice：标题取实例 name 兜底 instId；逐人发送 automation；单人异常吞掉继续；空白跳过")
    void 发送通知口径() {
        var d = new AutomationRouteService.RouteDecision();
        d.noticeUserIds = "u1,,u2";
        InstInfo inst = new InstInfo();
        inst.setName("请假流程");
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst));
        doThrow(new RuntimeException("im down")).when(notificationApplicationService)
                .sendNotification(eq("u1"), anyString(), anyString(), eq("automation"));

        service().sendNotice(d, INST_ID);

        ArgumentCaptor<String> content = ArgumentCaptor.forClass(String.class);
        verify(notificationApplicationService).sendNotification(eq("u1"), eq("流程自动化通知"), content.capture(), eq("automation"));
        assertThat(content.getValue()).isEqualTo("流程「请假流程」触发自动化通知，请关注。");
        verify(notificationApplicationService).sendNotification(eq("u2"), eq("流程自动化通知"), anyString(), eq("automation"));
        verify(notificationApplicationService, never()).sendNotification(eq(""), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("sendNotice：decision/instId 为空或无通知人 → 不触库；实例缺失标题用 instId")
    void 发送通知短路() {
        service().sendNotice(null, INST_ID);
        var d = new AutomationRouteService.RouteDecision();
        service().sendNotice(d, INST_ID);
        service().sendNotice(d, null);
        verifyNoInteractions(instInfoRepository, notificationApplicationService);

        d.noticeUserIds = "u1";
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        service().sendNotice(d, INST_ID);
        verify(notificationApplicationService).sendNotification(eq("u1"), eq("流程自动化通知"),
                eq("流程「" + INST_ID + "」触发自动化通知，请关注。"), eq("automation"));
    }
}
