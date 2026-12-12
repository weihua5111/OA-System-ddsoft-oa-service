package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FreeFlowApplicationService#approveFreeFlow} 行为锁定测试（AD-002 第十一批端口化先行）。
 *
 * <p>端口化前锁住现状：入参校验文案与顺序（流程实例ID/任务ID）、实例存在性/自由流程类型/
 * 状态准入三段校验文案、操作人识别兜底文案、任务存在性文案（「任务不存在或已完成: {taskId}」）、
 * 越权审批拦截文案与 assignee 传参、completeTask 变量集（opinion/approvalResult）、
 * pass/agree→status 3、reject/disagree→status 9、其他结果不改状态、结束快照触发。
 * 端口化只允许把 FlowableEngineService.getTaskById 换成 FlowableEngineGateway.findTaskById
 * （EngineTask 投影，null 语义等价），断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FreeFlowApplicationService 审批行为锁定")
@Tag("dev")
class FreeFlowApplicationServiceApproveBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final String TASK_ID = "task-001";
    private static final String OPERATOR = "1001";

    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private ProcessInstanceSnapshotService processInstanceSnapshotService;
    @Mock
    private TaskSupportService taskSupportService;
    @Mock
    private FlowableEngineService flowableEngineService;

    @InjectMocks
    private FreeFlowApplicationService service;

    private static Map<String, Object> params(String approvalResult) {
        Map<String, Object> params = new HashMap<>();
        params.put("instId", INST_ID);
        params.put("taskId", TASK_ID);
        params.put("opinion", "同意");
        if (approvalResult != null) {
            params.put("approvalResult", approvalResult);
        }
        return params;
    }

    private static InstInfo freeFlowInst() {
        InstInfo info = new InstInfo();
        info.setInstId(INST_ID);
        info.setBusinessType("freeflow");
        info.setDeleteStatus(0);
        info.setStatus(1);
        return info;
    }

    private void stubHappyPathUntilTask() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(freeFlowInst()));
        when(taskSupportService.resolveLoginUserId()).thenReturn(OPERATOR);
    }

    @Test
    @DisplayName("approve：instId 缺失抛「流程实例ID不能为空」，taskId 缺失抛「任务ID不能为空」")
    void approve入参校验文案与顺序() {
        Map<String, Object> noInst = new HashMap<>();
        noInst.put("taskId", TASK_ID);
        assertThatThrownBy(() -> service.approveFreeFlow(noInst))
                .hasMessage("流程实例ID不能为空");

        Map<String, Object> noTask = new HashMap<>();
        noTask.put("instId", INST_ID);
        assertThatThrownBy(() -> service.approveFreeFlow(noTask))
                .hasMessage("任务ID不能为空");

        verifyNoInteractions(flowableEngineService, flowableEngineGateway);
    }

    @Test
    @DisplayName("approve：实例不存在抛「流程实例不存在」")
    void approve实例不存在文案() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approveFreeFlow(params("pass")))
                .hasMessage("流程实例不存在");
    }

    @Test
    @DisplayName("approve：非自由流程抛「当前实例不是自由流程」")
    void approve非自由流程文案() {
        InstInfo info = freeFlowInst();
        info.setBusinessType("normal");
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(info));

        assertThatThrownBy(() -> service.approveFreeFlow(params("pass")))
                .hasMessage("当前实例不是自由流程");
    }

    @Test
    @DisplayName("approve：已删除或非运行中抛「当前流程状态不允许审批」")
    void approve状态准入文案() {
        InstInfo deleted = freeFlowInst();
        deleted.setDeleteStatus(1);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(deleted));
        assertThatThrownBy(() -> service.approveFreeFlow(params("pass")))
                .hasMessage("当前流程状态不允许审批");

        InstInfo finished = freeFlowInst();
        finished.setStatus(3);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(finished));
        assertThatThrownBy(() -> service.approveFreeFlow(params("pass")))
                .hasMessage("当前流程状态不允许审批");
    }

    @Test
    @DisplayName("approve：操作人无法识别抛「无法识别当前操作人，禁止审批」")
    void approve操作人识别兜底文案() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(freeFlowInst()));
        when(taskSupportService.resolveLoginUserId()).thenReturn(null);
        assertThatThrownBy(() -> service.approveFreeFlow(params("pass")))
                .hasMessage("无法识别当前操作人，禁止审批");

        when(taskSupportService.resolveLoginUserId()).thenReturn(" ");
        assertThatThrownBy(() -> service.approveFreeFlow(params("pass")))
                .hasMessage("无法识别当前操作人，禁止审批");
    }

    @Test
    @DisplayName("approve：任务不存在抛「任务不存在或已完成: {taskId}」")
    void approve任务不存在文案() {
        stubHappyPathUntilTask();
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.approveFreeFlow(params("pass")))
                .hasMessage("任务不存在或已完成: " + TASK_ID);
        verify(flowableEngineGateway, never()).completeTask(anyString(), anyMap());
    }

    @Test
    @DisplayName("approve：非办理人抛「无权审批该任务：当前用户不是办理人」，assignee 原样传入校验")
    void approve越权拦截文案与assignee传参() {
        stubHappyPathUntilTask();
        Task task = org.mockito.Mockito.mock(Task.class);
        when(task.getAssignee()).thenReturn("2002");
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(task);
        when(taskSupportService.isAuthorizedTaskHandler(TASK_ID, OPERATOR, "2002")).thenReturn(false);

        assertThatThrownBy(() -> service.approveFreeFlow(params("pass")))
                .hasMessage("无权审批该任务：当前用户不是办理人");
        verify(taskSupportService).isAuthorizedTaskHandler(TASK_ID, OPERATOR, "2002");
        verify(flowableEngineGateway, never()).completeTask(anyString(), anyMap());
    }

    @Test
    @DisplayName("approve：pass 完成任务并置状态 3、触发结束快照，变量集 opinion/approvalResult")
    void approve通过路径状态与快照() {
        stubHappyPathUntilTask();
        Task task = org.mockito.Mockito.mock(Task.class);
        when(task.getAssignee()).thenReturn(OPERATOR);
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(task);
        when(taskSupportService.isAuthorizedTaskHandler(TASK_ID, OPERATOR, OPERATOR)).thenReturn(true);

        service.approveFreeFlow(params("pass"));

        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(flowableEngineGateway).completeTask(eq(TASK_ID), captor.capture());
        assertThat(captor.getValue()).containsEntry("opinion", "同意").containsEntry("approvalResult", "pass");
        verify(instInfoRepository).updateStatus(INST_ID, 3);
        verify(processInstanceSnapshotService).persistEndSnapshot(INST_ID);
    }

    @Test
    @DisplayName("approve：agree 大小写不敏感等同 pass；approvalResult 缺省按 pass")
    void approve同意别名与缺省值() {
        stubHappyPathUntilTask();
        Task task = org.mockito.Mockito.mock(Task.class);
        when(task.getAssignee()).thenReturn(OPERATOR);
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(task);
        when(taskSupportService.isAuthorizedTaskHandler(TASK_ID, OPERATOR, OPERATOR)).thenReturn(true);

        service.approveFreeFlow(params("AGREE"));
        verify(instInfoRepository).updateStatus(INST_ID, 3);

        service.approveFreeFlow(params(null));
        verify(instInfoRepository, org.mockito.Mockito.times(2)).updateStatus(INST_ID, 3);
    }

    @Test
    @DisplayName("approve：reject/disagree 置状态 9 并触发结束快照")
    void approve驳回路径状态与快照() {
        stubHappyPathUntilTask();
        Task task = org.mockito.Mockito.mock(Task.class);
        when(task.getAssignee()).thenReturn(OPERATOR);
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(task);
        when(taskSupportService.isAuthorizedTaskHandler(TASK_ID, OPERATOR, OPERATOR)).thenReturn(true);

        service.approveFreeFlow(params("reject"));
        verify(instInfoRepository).updateStatus(INST_ID, 9);

        service.approveFreeFlow(params("DISAGREE"));
        verify(instInfoRepository, org.mockito.Mockito.times(2)).updateStatus(INST_ID, 9);
        verify(processInstanceSnapshotService, org.mockito.Mockito.times(2)).persistEndSnapshot(INST_ID);
    }

    @Test
    @DisplayName("approve：其他审批结果只完成任务，不改状态不触发快照")
    void approve其他结果不改状态() {
        stubHappyPathUntilTask();
        Task task = org.mockito.Mockito.mock(Task.class);
        when(task.getAssignee()).thenReturn(OPERATOR);
        when(flowableEngineService.getTaskById(TASK_ID)).thenReturn(task);
        when(taskSupportService.isAuthorizedTaskHandler(TASK_ID, OPERATOR, OPERATOR)).thenReturn(true);

        service.approveFreeFlow(params("abstain"));

        verify(flowableEngineGateway).completeTask(eq(TASK_ID), anyMap());
        verify(instInfoRepository, never()).updateStatus(anyString(), any());
        verify(processInstanceSnapshotService, never()).persistEndSnapshot(anyString());
    }
}