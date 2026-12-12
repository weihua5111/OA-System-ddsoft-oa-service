package org.flowengine.workflow.web.controller;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.workflow.dto.ExternalApplyDTO;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.service.ExternalUseService;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ExternalUseLegacyController 引擎直调路径行为锁定（wfapi1 重构前先写先绿）。
 *
 * <p>锁点：引擎方法委托参数位、异常文案与抛出顺序、管理员守卫、
 * 以及「待办任务 Map 无 stepId 键导致指定步骤必失败」的存量口径（只锁不修）。
 * 改绑 FlowableEngineGateway 后仅替换 mock 类型与 getTaskById→findTaskById 桩名，断言一字不改。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ExternalUseLegacyController 引擎委托与文案")
@Tag("dev")
class ExternalUseLegacyControllerEngineLockTest {

    @Mock
    private ExternalUseService externalUseService;
    @Mock
    private FlowableEngineGateway flowableEngineService;
    @Mock
    private TaskApplicationService taskApplicationService;

    @InjectMocks
    private ExternalUseLegacyController controller;

    private void stubInst(String status, String startUserId) {
        Map<String, Object> inst = new LinkedHashMap<>();
        inst.put("instId", "i1");
        inst.put("procId", "p1");
        inst.put("status", status);
        inst.put("startUserId", startUserId);
        when(externalUseService.queryInstWithoutApiKey("i1")).thenReturn(inst);
    }

    @Test
    @DisplayName("getSteps 组装 steps/history/firstStepForm，空 instId 抛「流程实例ID不能为空」")
    void getSteps组装与校验() {
        assertThatThrownBy(() -> controller.getSteps(" "))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例ID不能为空");

        stubInst("running", "u1");
        List<Map<String, Object>> pending = List.of(Map.of("taskId", "t1"));
        List<Map<String, Object>> history = List.of(Map.of("taskId", "t0"));
        when(flowableEngineService.getPendingTasksByInstanceId("i1")).thenReturn(pending);
        when(flowableEngineService.getHistoricTaskTimeline("i1")).thenReturn(history);
        ExternalApplyDTO apply = new ExternalApplyDTO();
        apply.setFirstStepId("s1");
        apply.setFormKey("f1");
        when(externalUseService.getApplyStep("p1")).thenReturn(apply);

        R<Map<String, Object>> r = controller.getSteps("i1");
        Map<String, Object> data = r.getData();
        assertThat(data.get("instId")).isEqualTo("i1");
        assertThat(data.get("steps")).isSameAs(pending);
        assertThat(data.get("history")).isSameAs(history);
        @SuppressWarnings("unchecked")
        Map<String, Object> firstStepForm = (Map<String, Object>) data.get("firstStepForm");
        assertThat(firstStepForm.get("stepId")).isEqualTo("s1");
        assertThat(firstStepForm.get("formId")).isEqualTo("f1");
        assertThat(firstStepForm.get("formVersion")).isEqualTo("");
    }

    @Test
    @DisplayName("submit 无待办抛「流程任务不存在或已被处理」；无 stepId 取首个任务提交")
    void submit首任务提交() {
        when(flowableEngineService.getPendingTasksByInstanceId("i1")).thenReturn(List.of());
        assertThatThrownBy(() -> controller.submit("i1", null, "同意", null))
                .hasMessage("流程任务不存在或已被处理");

        when(flowableEngineService.getPendingTasksByInstanceId("i1"))
                .thenReturn(List.of(Map.of("taskId", "t1", "taskName", "n")));
        R<Map<String, Object>> r = controller.submit("i1", null, "同意", "u9");
        ArgumentCaptor<TaskActionDTO> captor = ArgumentCaptor.forClass(TaskActionDTO.class);
        verify(taskApplicationService).completeTask(eq("t1"), captor.capture());
        assertThat(captor.getValue().getActionType()).isEqualTo("submit");
        assertThat(captor.getValue().getApprovalResult()).isEqualTo(1);
        assertThat(captor.getValue().getOpinion()).isEqualTo("同意");
        assertThat(captor.getValue().getUserId()).isEqualTo("u9");
        assertThat(r.getData().get("taskId")).isEqualTo("t1");
        assertThat(r.getData().get("action")).isEqualTo("submit");
        // 存量口径：引擎待办 Map 无 stepId 键，返回 stepId 恒 null（只锁不修）
        assertThat(r.getData().get("stepId")).isNull();
    }

    @Test
    @DisplayName("submit 指定 stepId 时因待办 Map 无 stepId 键必抛「指定步骤不存在或不可办理」（存量口径）")
    void submit指定步骤存量口径() {
        when(flowableEngineService.getPendingTasksByInstanceId("i1"))
                .thenReturn(List.of(Map.of("taskId", "t1")));
        assertThatThrownBy(() -> controller.submit("i1", "s1", null, null))
                .hasMessage("指定步骤不存在或不可办理");
        verify(taskApplicationService, never()).completeTask(anyString(), any());
    }

    @Test
    @DisplayName("withdraw 已结束/非发起人拒绝文案与顺序，成功时三参透传引擎")
    void withdraw边界与委托() {
        stubInst("completed", "u1");
        assertThatThrownBy(() -> controller.withdraw("i1", "u1", "r"))
                .hasMessage("流程已结束，不允许撤回");

        stubInst("running", "u1");
        assertThatThrownBy(() -> controller.withdraw("i1", "u2", "r"))
                .hasMessage("仅流程发起人可撤回");

        R<Map<String, Object>> r = controller.withdraw("i1", "u1", "r");
        verify(flowableEngineService).withdrawProcess("i1", "u1", "r");
        assertThat(r.getData().get("action")).isEqualTo("withdraw");
        assertThat(r.getData().get("instId")).isEqualTo("i1");
    }

    @Test
    @DisplayName("getHistory 字段映射与顺序逐字保持（stepName 取 name 键）")
    void getHistory字段映射() {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("taskId", "t1");
        item.put("stepId", "s1");
        item.put("name", "审批");
        item.put("assignee", "u1");
        item.put("startTime", "2026-12-12 10:00:00");
        item.put("endTime", "2026-12-12 11:00:00");
        item.put("duration", 3600L);
        when(flowableEngineService.getHistoricTaskTimeline("i1")).thenReturn(List.of(item));

        R<List<Map<String, Object>>> r = controller.getHistory("i1");
        Map<String, Object> m = r.getData().get(0);
        assertThat(m.keySet()).containsExactly("taskId", "stepId", "stepName", "assignee", "startTime", "endTime", "duration");
        assertThat(m.get("stepName")).isEqualTo("审批");
        assertThat(m.get("duration")).isEqualTo(3600L);
    }

    @Test
    @DisplayName("handleTask 先查任务再校验结果；reject/approve 分派参数位保持")
    void handleTask分派() {
        assertThatThrownBy(() -> controller.handleTask("t1", null, "o", "u1"))
                .hasMessage("审批结果不能为空");
        InOrder order = inOrder(flowableEngineService);
        order.verify(flowableEngineService).findTaskById("t1");

        controller.handleTask("t1", "reject", "不同意", "u1");
        verify(taskApplicationService).rejectTask("t1", "不同意", "u1");

        controller.handleTask("t1", "approve", "同意", "u1");
        ArgumentCaptor<TaskActionDTO> captor = ArgumentCaptor.forClass(TaskActionDTO.class);
        verify(taskApplicationService).completeTask(eq("t1"), captor.capture());
        assertThat(captor.getValue().getActionType()).isEqualTo("approve");
    }

    @Test
    @DisplayName("transfer 管理员守卫文案，先查任务再 forwardTask 三参透传")
    void transfer委托() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> controller.transfer("t1", "u2", "r"))
                    .hasMessage("无权限执行旧版外部引擎操作，请联系管理员");

            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            controller.transfer("t1", "u2", "r");
            InOrder order = inOrder(flowableEngineService);
            order.verify(flowableEngineService).findTaskById("t1");
            order.verify(flowableEngineService).forwardTask("t1", "u2", "r");
        }
    }

    @Test
    @DisplayName("delegate 先查任务再走应用服务 delegateTask，第三参恒 null")
    void delegate委托() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            controller.delegate("t1", "u2", "r");
            InOrder order = inOrder(flowableEngineService, taskApplicationService);
            order.verify(flowableEngineService).findTaskById("t1");
            order.verify(taskApplicationService).delegateTask("t1", "u2", null);
        }
    }

    @Test
    @DisplayName("getVariables 原样透传；setVariables 跳过空白键逐条 setVariable")
    void variables读写() {
        Map<String, Object> vars = Map.of("a", 1);
        when(flowableEngineService.getVariables("i1")).thenReturn(vars);
        assertThat(controller.getVariables("i1").getData()).isSameAs(vars);

        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            stubInst("running", "u1");
            Map<String, Object> input = new LinkedHashMap<>();
            input.put("x", 1);
            input.put(" ", 2);
            input.put("y", 3);
            controller.setVariables("i1", input);
            verify(flowableEngineService).setVariable("i1", "x", 1);
            verify(flowableEngineService).setVariable("i1", "y", 3);
            verify(flowableEngineService, never()).setVariable(eq("i1"), eq(" "), any());
        }
    }

    @Test
    @DisplayName("setVariables 空变量抛「变量不能为空」")
    void setVariables空变量() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            stubInst("running", "u1");
            assertThatThrownBy(() -> controller.setVariables("i1", Map.of()))
                    .hasMessage("变量不能为空");
        }
    }

    @Test
    @DisplayName("getAssignees 把 getSignUsers 字符串列表包装为 userId/userName 双键")
    void getAssignees包装() {
        stubInst("running", "u1");
        when(flowableEngineService.getSignUsers("i1", "s1")).thenReturn(List.of("u1", "u2"));
        R<List<Map<String, Object>>> r = controller.getAssignees("i1", "s1");
        assertThat(r.getData()).hasSize(2);
        assertThat(r.getData().get(0)).containsEntry("userId", "u1").containsEntry("userName", "u1");
    }

    @Test
    @DisplayName("setAssignees 逐个 addSign（parallel），空白元素跳过")
    void setAssignees逐个加签() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            stubInst("running", "u1");
            controller.setAssignees("i1", "s1", java.util.Arrays.asList("u1", "", null, "u2"));
            verify(flowableEngineService).addSign("i1", "s1", "u1", "parallel");
            verify(flowableEngineService).addSign("i1", "s1", "u2", "parallel");
            verify(flowableEngineService, never()).addSign(eq("i1"), eq("s1"), eq(""), anyString());
        }
    }

    @Test
    @DisplayName("getSignStatus 透传 getSignProgress；getCurrentNodes 映射 running 时间线")
    void signStatus与currentNodes() {
        stubInst("running", "u1");
        Map<String, Object> progress = Map.of("total", 2);
        when(flowableEngineService.getSignProgress("i1", "s1")).thenReturn(progress);
        assertThat(controller.getSignStatus("i1", "s1").getData()).isSameAs(progress);

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("taskId", "t1");
        item.put("stepId", "s1");
        item.put("name", "审批");
        item.put("assignee", "u1");
        item.put("startTime", "2026-12-12 10:00:00");
        when(flowableEngineService.getRunningTaskTimeline("i1")).thenReturn(List.of(item));
        Map<String, Object> m = controller.getCurrentNodes("i1").getData().get(0);
        assertThat(m.keySet()).containsExactlyInAnyOrder("taskId", "stepId", "stepName", "assignee", "startTime");
        assertThat(m.get("stepName")).isEqualTo("审批");
    }

    @Test
    @DisplayName("getProcessDiagram 先校验申请步骤再取 SVG")
    void getProcessDiagram委托() {
        when(flowableEngineService.getProcessTraceSvg("p1")).thenReturn("<svg/>");
        R<Map<String, Object>> r = controller.getProcessDiagram("p1");
        verify(externalUseService).getApplyStep("p1");
        assertThat(r.getData().get("diagramSvg")).isEqualTo("<svg/>");
        assertThat(r.getData().get("procId")).isEqualTo("p1");
    }

    @Test
    @DisplayName("signPass/signReject 先查任务再分派，signReject 第三参恒 null")
    void signPass与signReject() {
        controller.signPass("t1", "同意");
        ArgumentCaptor<TaskActionDTO> captor = ArgumentCaptor.forClass(TaskActionDTO.class);
        verify(taskApplicationService).completeTask(eq("t1"), captor.capture());
        assertThat(captor.getValue().getActionType()).isEqualTo("signPass");
        assertThat(captor.getValue().getApprovalResult()).isEqualTo(1);

        controller.signReject("t1", "不同意");
        verify(taskApplicationService).rejectTask("t1", "不同意", null);
        verify(flowableEngineService, org.mockito.Mockito.times(2)).findTaskById("t1");
    }
}