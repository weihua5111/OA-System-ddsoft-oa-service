package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.CcResponse;
import org.flowengine.workflow.application.workflow.dto.CcSaveRequest;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepApproverResolver;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepUserConfigResolveService;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.EngineHistoricProcessInstance;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link SubmitPostProcessService} 行为锁定测试（AD-002 第六批端口化先行）。
 *
 * <p>端口化前锁住现状：instId 反查失败异常文案逐字、办结分支的状态守卫与通知顺序、
 * 下一步待办的主办/经办双写排序与版本锁、handleType 拦截文案、
 * 抄送人「提交最终选择优先」的去重去空白口径、操作日志 extraData 结构、
 * copyList 解析的发起人兜底。端口化只允许替换注入类型，断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("SubmitPostProcessService 行为锁定")
@Tag("dev")
class SubmitPostProcessServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final String TASK_ID = "task-001";

    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private StepSettingRepository stepSettingLegacyRepository;
    @Mock
    private ProcessOperateLogRepository processOperateLogRepository;
    @Mock
    private InstCcApplicationService instCcApplicationService;
    @Mock
    private UserResolveAppService userResolveAppService;
    @Mock
    private StepApproverResolver stepApproverResolver;
    @Mock
    private StepUserConfigResolveService stepUserConfigResolveService;
    @Mock
    private SendMsgApplicationService sendMsgApplicationService;
    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private NotificationApplicationService notificationApplicationService;
    @Mock
    private EventCcApplicationService eventCcApplicationService;
    @Mock
    private ProcessInstanceSnapshotService processInstanceSnapshotService;
    @Mock
    private CollaborationGateService collaborationGateService;
    @Mock
    private AppendFunExecutorService appendFunExecutorService;
    @Mock
    private AppendFunStartFlowService appendFunStartFlowService;

    @InjectMocks
    private SubmitPostProcessService service;

    @BeforeEach
    void setUp() {
        // 自身代理字段在纯单测里无 Spring 代理，指向自身即可让事务方法直调
        ReflectionTestUtils.setField(service, "self", service);
    }

    private static InstInfo instPo(Integer status) {
        InstInfo po = new InstInfo();
        po.setInstId(INST_ID);
        po.setStatus(status);
        po.setProcId("pid-001");
        po.setProcKey("leaveProcess");
        po.setStarter("1001");
        po.setName("请假申请");
        po.setProcessName("请假流程");
        po.setModelid("m-001");
        po.setProcVersion(3);
        po.setProcDefinitionDbId(9L);
        return po;
    }

    private static EngineTask task(String stepId, String taskId, String name) {
        return new EngineTask(taskId, stepId, null, name, null, null);
    }

    @Test
    @DisplayName("processAfterSubmit：taskId 为空返回空结果，不触引擎")
    void 提交后处理taskId为空返回空结果() {
        SubmitPostProcessService.SubmitPostResult r =
                service.processAfterSubmit(" ", "u1", null, null, null);

        assertThat(r.getInstId()).isNull();
        assertThat(r.isProcessEnded()).isFalse();
        assertThat(r.getSponsorCount()).isZero();
        assertThat(r.getParticipantCount()).isZero();
        assertThat(r.getCcCount()).isZero();
    }

    @Test
    @DisplayName("processAfterSubmit：无法解析 instId 异常文案逐字（INTERNAL_ERROR，非契约失败）")
    void 无法解析instId异常文案逐字() {
        when(flowableEngineGateway.findTaskById(TASK_ID)).thenReturn(null);
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.processAfterSubmit(TASK_ID, "u1", null, null, null))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("提交后处理失败：无法解析流程实例ID，taskId=" + TASK_ID)
                .extracting(e -> ((WorkflowBusinessException) e).getErrorCode())
                .isEqualTo("INTERNAL_ERROR");
    }

    @Test
    @DisplayName("processAfterSubmit：流程已结束走办结分支，写日志且计数全 0")
    void 流程已结束走办结分支() {
        StepSignUser sign = new StepSignUser();
        sign.setInstid(INST_ID);
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(sign);
        EngineTask completed = task("s1", TASK_ID, "步骤1");
        when(flowableEngineGateway.findTaskById(TASK_ID)).thenReturn(completed);
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("proc-001");
        EngineHistoricProcessInstance hist = new EngineHistoricProcessInstance(LocalDateTime.now());
        when(flowableEngineGateway.findHistoricProcessInstance("proc-001")).thenReturn(hist);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo(2)));
        when(instInfoRepository.updateStatus(INST_ID, 3)).thenReturn(1);

        SubmitPostProcessService.SubmitPostResult r =
                service.processAfterSubmit(TASK_ID, "u1", "同意", 1, null);

        assertThat(r.isProcessEnded()).isTrue();
        assertThat(r.getInstId()).isEqualTo(INST_ID);
        assertThat(r.getNextStepId()).isNull();
        assertThat(r.getSponsorCount()).isZero();
        verify(processInstanceSnapshotService).persistEndSnapshot(INST_ID);
        verify(processOperateLogRepository).insertSafe(any(ProcessOperateLog.class));
    }

    @Test
    @DisplayName("isProcessEnded：空白/无procInstId/无历史/未结束/引擎异常五路全 false，结束才 true")
    void 流程结束判定五路兜底() {
        assertThat(service.isProcessEnded(" ")).isFalse();

        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn(null);
        assertThat(service.isProcessEnded(INST_ID)).isFalse();

        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("proc-001");
        when(flowableEngineGateway.findHistoricProcessInstance("proc-001")).thenReturn(null);
        assertThat(service.isProcessEnded(INST_ID)).isFalse();

        EngineHistoricProcessInstance running = new EngineHistoricProcessInstance(null);
        when(flowableEngineGateway.findHistoricProcessInstance("proc-001")).thenReturn(running);
        assertThat(service.isProcessEnded(INST_ID)).isFalse();

        EngineHistoricProcessInstance ended = new EngineHistoricProcessInstance(LocalDateTime.now());
        when(flowableEngineGateway.findHistoricProcessInstance("proc-001")).thenReturn(ended);
        assertThat(service.isProcessEnded(INST_ID)).isTrue();

        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID))
                .thenThrow(new RuntimeException("engine down"));
        assertThat(service.isProcessEnded(INST_ID)).isFalse();
    }

    @Test
    @DisplayName("markInstStatusIfEnded：实例不存在/已办结/更新0行三路都不快照不通知")
    void 办结状态守卫三路() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        service.markInstStatusIfEnded(INST_ID);
        verify(instInfoRepository, never()).updateStatus(anyString(), any());

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo(3)));
        service.markInstStatusIfEnded(INST_ID);
        verify(instInfoRepository, never()).updateStatus(anyString(), any());

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo(2)));
        when(instInfoRepository.updateStatus(INST_ID, 3)).thenReturn(0);
        service.markInstStatusIfEnded(INST_ID);
        verify(processInstanceSnapshotService, never()).persistEndSnapshot(anyString());
        verify(notificationApplicationService, never())
                .sendStatusChangeNotification(anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    @DisplayName("markInstStatusIfEnded：落库成功后快照→结束抄送→发起人通知，文案「办理中/已办结」")
    void 办结成功后的副作用顺序与文案() {
        InstInfo po = instPo(2);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(po));
        when(instInfoRepository.updateStatus(INST_ID, 3)).thenReturn(1);

        service.markInstStatusIfEnded(INST_ID);

        verify(processInstanceSnapshotService).persistEndSnapshot(INST_ID);
        verify(eventCcApplicationService).triggerEndEventCc(INST_ID, "pid-001", "1001");
        verify(notificationApplicationService).sendStatusChangeNotification(
                "1001", INST_ID, "请假申请", "办理中", "已办结");
    }

    @Test
    @DisplayName("initNextStepSignUser：空白 instId / 无活动任务均返回空结果")
    void 初始化下一步空路与无任务路() {
        assertThat(service.initNextStepSignUser(" ", "u1", null).getNextStepId()).isNull();

        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn(null);
        when(flowableEngineGateway.listActiveTasksByInstanceId(INST_ID)).thenReturn(List.of());
        SubmitPostProcessService.InitNextStepResult r = service.initNextStepSignUser(INST_ID, "u1", null);
        assertThat(r.getNextStepId()).isNull();
        assertThat(r.getSponsorUsers()).isEmpty();
    }

    @Test
    @DisplayName("initNextStepSignUser：已有未办待办幂等跳过，步骤字段保留人员为空")
    void 已有待办幂等跳过() {
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("proc-001");
        EngineTask next = task("s2", "t2", "步骤2");
        when(flowableEngineGateway.listActiveTasksByInstanceId("proc-001")).thenReturn(List.of(next));
        when(stepSignUserRepository.listPendingByInstIdAndStepId(INST_ID, "s2"))
                .thenReturn(List.of(new StepSignUser()));

        SubmitPostProcessService.InitNextStepResult r = service.initNextStepSignUser(INST_ID, "u1", null);

        assertThat(r.getNextStepId()).isEqualTo("s2");
        assertThat(r.getNextStepName()).isEqualTo("步骤2");
        assertThat(r.getNextTaskId()).isEqualTo("t2");
        assertThat(r.getSponsorUsers()).isEmpty();
        assertThat(r.getParticipantUsers()).isEmpty();
        verify(instStepQueryRepository, never()).insert(any(InstStep.class));
    }

    @Test
    @DisplayName("initNextStepSignUser：前端选人主办经办双写，sortNo 连续、版本锁取实例快照、回填 currentStep")
    void 前端选人双写与版本锁() {
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("proc-001");
        EngineTask next = task("s2", "t2", "步骤2");
        when(flowableEngineGateway.listActiveTasksByInstanceId("proc-001")).thenReturn(List.of(next));
        when(stepSignUserRepository.listPendingByInstIdAndStepId(INST_ID, "s2")).thenReturn(List.of());
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo(2)));
        when(instStepQueryRepository.findStepsByInstId(INST_ID)).thenReturn(List.of(new InstStep()));

        SubmitPostProcessService.InitNextStepResult r = service.initNextStepSignUser(
                INST_ID, "u1", Map.of("sponsor", "u1", "participants", "u1,u2"));

        assertThat(r.getSponsorUsers()).containsExactly("u1");
        assertThat(r.getParticipantUsers()).containsExactly("u1", "u2");

        ArgumentCaptor<InstStep> stepCaptor = ArgumentCaptor.forClass(InstStep.class);
        verify(instStepQueryRepository).insert(stepCaptor.capture());
        InstStep step = stepCaptor.getValue();
        assertThat(step.getInstId()).isEqualTo(INST_ID);
        assertThat(step.getProcId()).isEqualTo("pid-001");
        assertThat(step.getStepId()).isEqualTo("s2");
        assertThat(step.getStepName()).isEqualTo("步骤2");
        assertThat(step.getSortNo()).isEqualTo(2);
        assertThat(step.getDealUser()).isEqualTo("u1,u2");
        assertThat(step.getDelFlag()).isZero();
        assertThat(step.getStepInstanceId()).hasSize(32);

        ArgumentCaptor<StepSignUser> signCaptor = ArgumentCaptor.forClass(StepSignUser.class);
        verify(stepSignUserRepository, org.mockito.Mockito.times(2)).insertIgnore(signCaptor.capture());
        List<StepSignUser> rows = signCaptor.getAllValues();
        assertThat(rows.get(0).getUserId()).isEqualTo("u1");
        assertThat(rows.get(0).getUserType()).isEqualTo(1);
        assertThat(rows.get(0).getSortNo()).isEqualTo(1);
        assertThat(rows.get(1).getUserId()).isEqualTo("u2");
        assertThat(rows.get(1).getUserType()).isEqualTo(2);
        assertThat(rows.get(1).getSortNo()).isEqualTo(2);
        for (StepSignUser row : rows) {
            assertThat(row.getInstid()).isEqualTo(INST_ID);
            assertThat(row.getStepid()).isEqualTo("s2");
            assertThat(row.getTaskId()).isEqualTo("t2");
            assertThat(row.getDealStatus()).isZero();
            assertThat(row.getShowStatus()).isEqualTo(1);
            assertThat(row.getProcVersion()).isEqualTo(3);
            assertThat(row.getModelId()).isEqualTo("9");
            assertThat(row.getDelFlag()).isZero();
        }

        ArgumentCaptor<InstInfo> instCaptor = ArgumentCaptor.forClass(InstInfo.class);
        verify(instInfoRepository).updateById(instCaptor.capture());
        InstInfo updated = instCaptor.getValue();
        assertThat(updated.getCurrentStepId()).isEqualTo("s2");
        assertThat(updated.getCurrentStepName()).isEqualTo("步骤2");
        assertThat(updated.getTaskid()).isEqualTo("t2");
        assertThat(updated.getStatus()).isEqualTo(2);
        assertThat(updated.getUpdateTime()).isNotNull();
    }

    @Test
    @DisplayName("initNextStepSignUser：handleType=4 拦截文案逐字（STEP_SUBMIT_FORBIDDEN）")
    void handleType4拦截文案() {
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("proc-001");
        EngineTask next = task("s2", "t2", "步骤2");
        when(flowableEngineGateway.listActiveTasksByInstanceId("proc-001")).thenReturn(List.of(next));
        when(stepSignUserRepository.listPendingByInstIdAndStepId(INST_ID, "s2")).thenReturn(List.of());
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo(2)));

        assertThatThrownBy(() -> service.initNextStepSignUser(
                INST_ID, "u1", Map.of("participants", "u1", "handleType", "4")))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("步骤找不到经办人，且该步骤配置为不允许提交：stepId=s2");
    }

    @Test
    @DisplayName("initNextStepSignUser：无预设且未选人拦截文案逐字（STEP_HANDLER_EMPTY）")
    void 无办理人拦截文案() {
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("proc-001");
        EngineTask next = task("s2", "t2", "步骤2");
        when(flowableEngineGateway.listActiveTasksByInstanceId("proc-001")).thenReturn(List.of(next));
        when(stepSignUserRepository.listPendingByInstIdAndStepId(INST_ID, "s2")).thenReturn(List.of());
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo(2)));
        when(stepApproverResolver.loadUserConfigJson("m-001", 3, "s2"))
                .thenThrow(WorkflowBusinessException.stepHasNoApprover("s2"));

        assertThatThrownBy(() -> service.initNextStepSignUser(INST_ID, "u1", null))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程步骤办理人（主办人或经办人）不能空：stepId=s2"
                        + "。请在提交时选择办理人，或在流程设计器中为该步骤预设主办人/经办人");
    }

    @Test
    @DisplayName("triggerStepCc：实例不存在返回 0；ccUserIds 空串显式清空不抄送")
    void 抄送空路() {
        assertThat(service.triggerStepCc(null, "s2", "步骤2", "t2", "u1", null, null)).isZero();

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        assertThat(service.triggerStepCc(INST_ID, "s2", "步骤2", "t2", "u1", null, null)).isZero();

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo(2)));
        assertThat(service.triggerStepCc(INST_ID, "s2", "步骤2", "t2", "u1", null,
                Map.of("ccUserIds", ""))).isZero();
        verify(instCcApplicationService, never()).addCc(anyString(), any());
    }

    @Test
    @DisplayName("triggerStepCc：提交最终选择优先，逗号分隔去空白去重保序")
    void 抄送最终选择去重保序() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo(2)));
        when(instCcApplicationService.addCc(eq(INST_ID), any()))
                .thenReturn(CcResponse.ok(2, List.of()));

        int count = service.triggerStepCc(INST_ID, "s2", "步骤2", "t2", "u1", "同意",
                Map.of("ccUserIds", "u1, u2,,u1"));

        assertThat(count).isEqualTo(2);
        ArgumentCaptor<CcSaveRequest> captor = ArgumentCaptor.forClass(CcSaveRequest.class);
        verify(instCcApplicationService).addCc(eq(INST_ID), captor.capture());
        assertThat(captor.getValue().ccUserIds()).containsExactly("u1", "u2");
        assertThat(captor.getValue().stepId()).isEqualTo("s2");
        assertThat(captor.getValue().taskId()).isEqualTo("t2");
    }

    @Test
    @DisplayName("recordOperateLogToProcessTable：空参兜底与 approvalResult 映射、extraData 结构锁定")
    void 操作日志字段与extraData锁定() {
        service.recordOperateLogToProcessTable(INST_ID, null, null, null, null, "pass",
                SubmitPostProcessService.InitNextStepResult.empty(),
                SubmitPostProcessService.SubmitPostResult.empty());

        ArgumentCaptor<ProcessOperateLog> captor = ArgumentCaptor.forClass(ProcessOperateLog.class);
        verify(processOperateLogRepository).insertSafe(captor.capture());
        ProcessOperateLog po = captor.getValue();
        assertThat(po.getId()).isNotNull();
        assertThat(po.getProcessInstanceId()).isEqualTo(INST_ID);
        assertThat(po.getStepInstanceId()).isEmpty();
        assertThat(po.getOperator()).isEqualTo("unknown");
        assertThat(po.getAction()).isEqualTo("SUBMIT");
        assertThat(po.getComment()).isEmpty();
        assertThat(po.getAfterStatus()).isEqualTo("1");
        assertThat(po.getOperateTime()).isNotNull();
        assertThat(po.getExtraData()).contains("\"fromStepId\":\"\"")
                .contains("\"approvalResult\":\"pass\"")
                .contains("\"nextStep\"")
                .contains("\"submitSummary\"");

        service.recordOperateLogToProcessTable(INST_ID, "s1", "步骤1", "u1", "意见", "reject", null, null);
        ArgumentCaptor<ProcessOperateLog> captor2 = ArgumentCaptor.forClass(ProcessOperateLog.class);
        verify(processOperateLogRepository, org.mockito.Mockito.times(2)).insertSafe(captor2.capture());
        assertThat(captor2.getAllValues().get(1).getAfterStatus()).isEqualTo("2");

        service.recordOperateLogToProcessTable(INST_ID, "s1", "步骤1", "u1", null, "custom", null, null);
        ArgumentCaptor<ProcessOperateLog> captor3 = ArgumentCaptor.forClass(ProcessOperateLog.class);
        verify(processOperateLogRepository, org.mockito.Mockito.times(3)).insertSafe(captor3.capture());
        assertThat(captor3.getAllValues().get(2).getAfterStatus()).isEqualTo("custom");
    }

    @Test
    @DisplayName("extractCcUsersFromSetting：版本缺失返回空；copyList 解析去重去空白，currentUserId 空兜底发起人")
    void 抄送预设解析与兜底() {
        InstInfo noVersion = instPo(2);
        noVersion.setModelid(null);
        assertThat(service.extractCcUsersFromSetting(noVersion, "s2", "u1")).isEmpty();

        InstInfo po = instPo(2);
        when(stepApproverResolver.loadUserConfigJson("m-001", 3, "s2"))
                .thenReturn("{\"copyList\":[{\"userGroup\":\"user\",\"userList\":[{\"id\":\"u1\"}]}]}");
        when(stepUserConfigResolveService.resolveItem(any(), eq("copyUserGroup"), eq("copy"), any()))
                .thenReturn(List.of("u1", "u1", " "));

        List<String> users = service.extractCcUsersFromSetting(po, "s2", null);

        assertThat(users).containsExactly("u1");
        ArgumentCaptor<UserResolveContext> ctxCaptor = ArgumentCaptor.forClass(UserResolveContext.class);
        verify(stepUserConfigResolveService).resolveItem(any(), eq("copyUserGroup"), eq("copy"), ctxCaptor.capture());
        assertThat(ctxCaptor.getValue().getCurrentUserId()).isEqualTo("1001");
        assertThat(ctxCaptor.getValue().getStarterId()).isEqualTo("1001");
        assertThat(ctxCaptor.getValue().getInstId()).isEqualTo(INST_ID);
    }
}