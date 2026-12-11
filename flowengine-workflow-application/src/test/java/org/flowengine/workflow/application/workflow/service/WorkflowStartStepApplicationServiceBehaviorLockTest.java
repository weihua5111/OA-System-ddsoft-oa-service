package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.StartStepInitContext;
import org.flowengine.workflow.application.workflow.enums.StartMode;
import org.flowengine.workflow.application.workflow.enums.TriggerScene;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepApproverResolver;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepUserConfigResolveService;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.ProcessDefinitionVersionRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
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

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link WorkflowStartStepApplicationService} 行为锁定测试（AD-002 第六批端口化先行）。
 *
 * <p>端口化前锁住现状：幂等命中回传已有待办人、inst_step 写入失败与待办全失败的
 * failed 文案逐字、手动发起同人双写排序、附加操作覆盖首步人员、外部发起配置解析、
 * 无运行时任务时 BPMN 正则解析与虚拟 taskId、启动快照冻结/不覆盖/兜底三路、
 * procVersion 写库现场兜底解析。端口化只允许替换注入类型，断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("WorkflowStartStepApplicationService 行为锁定")
@Tag("dev")
class WorkflowStartStepApplicationServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";

    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private UserResolveAppService userResolveAppService;
    @Mock
    private WorkflowModelRepository workflowModelRepository;
    @Mock
    private StepApproverResolver stepApproverResolver;
    @Mock
    private StepUserConfigResolveService stepUserConfigResolveService;
    @Mock
    private ProcessDefinitionVersionRepository processDefinitionVersionRepository;
    @Mock
    private NotificationApplicationService notificationApplicationService;
    @Mock
    private ProcessInstanceSnapshotService processInstanceSnapshotService;

    @InjectMocks
    private WorkflowStartStepApplicationService service;

    private static StartStepInitContext.StartStepInitContextBuilder ctx() {
        return StartStepInitContext.builder()
                .instId(INST_ID)
                .procId("mk:3:dep")
                .procKey("mk")
                .starterId("1001")
                .startMode(StartMode.MANUAL_START)
                .triggerScene(TriggerScene.FRONTEND_BUTTON)
                .procVersion(5)
                .modelId("m-1");
    }

    private static InstInfo instPo() {
        InstInfo po = new InstInfo();
        po.setInstId(INST_ID);
        po.setProcId("mk:3:dep");
        po.setProcKey("mk");
        po.setStarter("1001");
        po.setStatus(1);
        return po;
    }

    private static EngineTask task(String stepId, String taskId, String name) {
        return new EngineTask(taskId, stepId, null, name, null, null);
    }

    private void mockRuntimeTask() {
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of());
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("proc-001");
        EngineTask first = task("s1", "t1", "步骤1");
        when(flowableEngineGateway.listActiveTasksByInstanceId("proc-001")).thenReturn(List.of(first));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));
    }

    @Test
    @DisplayName("initStartStep：ctx 为 null / instId 空白均 notWritten 且不触库")
    void 上下文为空跳过() {
        assertThat(service.initStartStep(null).isWritten()).isFalse();
        assertThat(service.initStartStep(null).isFailed()).isFalse();

        WorkflowStartStepApplicationService.StartStepResult r =
                service.initStartStep(StartStepInitContext.builder().instId(" ").build());
        assertThat(r.isWritten()).isFalse();
        assertThat(r.isFailed()).isFalse();
        verify(instStepQueryRepository, never()).insert(any(InstStep.class));
    }

    @Test
    @DisplayName("initStartStep：幂等命中回传已有待办人（去 null 保序），不再写任何表")
    void 幂等命中回传已有待办人() {
        StepSignUser r1 = new StepSignUser();
        r1.setUserId("u1");
        StepSignUser r2 = new StepSignUser();
        r2.setUserId("u2");
        StepSignUser r3 = new StepSignUser();
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of(r1, r2, r3));

        WorkflowStartStepApplicationService.StartStepResult r = service.initStartStep(ctx().build());

        assertThat(r.isWritten()).isFalse();
        assertThat(r.isFailed()).isFalse();
        assertThat(r.getAssigneeUsers()).containsExactly("u1", "u2");
        verify(instStepQueryRepository, never()).insert(any(InstStep.class));
        verify(stepSignUserRepository, never()).insert(any(StepSignUser.class));
    }

    @Test
    @DisplayName("initStartStep：无运行时任务且无 BPMN 模型 → notWritten 不算失败")
    void 无任务无模型跳过() {
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of());
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn(null);
        when(flowableEngineGateway.listActiveTasksByInstanceId(INST_ID)).thenReturn(List.of());
        when(workflowModelRepository.findByModelKey("mk")).thenReturn(Optional.empty());

        WorkflowStartStepApplicationService.StartStepResult r = service.initStartStep(ctx().build());

        assertThat(r.isWritten()).isFalse();
        assertThat(r.isFailed()).isFalse();
    }

    @Test
    @DisplayName("initStartStep：无运行时任务走 BPMN 正则解析，虚拟 taskId 为 stepId_UUID 前缀")
    void 无运行时任务走BPMN解析() {
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of());
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn(null);
        when(flowableEngineGateway.listActiveTasksByInstanceId(INST_ID)).thenReturn(List.of());
        WorkflowModel model = WorkflowModel.builder()
                .bpmnXml("<bpmn:definitions><bpmn:userTask id=\"u1\" name=\"第一步\"/></bpmn:definitions>")
                .build();
        when(workflowModelRepository.findByModelKey("mk")).thenReturn(Optional.of(model));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));

        WorkflowStartStepApplicationService.StartStepResult r = service.initStartStep(ctx().build());

        assertThat(r.isWritten()).isTrue();
        ArgumentCaptor<InstStep> captor = ArgumentCaptor.forClass(InstStep.class);
        verify(instStepQueryRepository).insert(captor.capture());
        assertThat(captor.getValue().getStepId()).isEqualTo("u1");
        assertThat(captor.getValue().getStepName()).isEqualTo("第一步");
        ArgumentCaptor<StepSignUser> signCaptor = ArgumentCaptor.forClass(StepSignUser.class);
        verify(stepSignUserRepository, times(2)).insert(signCaptor.capture());
        assertThat(signCaptor.getAllValues().get(0).getTaskId()).startsWith("u1_");
    }

    @Test
    @DisplayName("initStartStep：inst_step 写入失败 failed 文案逐字，不再写待办")
    void 步骤记录写入失败文案() {
        mockRuntimeTask();
        when(instStepQueryRepository.insert(any(InstStep.class))).thenThrow(new RuntimeException("db down"));

        WorkflowStartStepApplicationService.StartStepResult r = service.initStartStep(ctx().build());

        assertThat(r.isWritten()).isFalse();
        assertThat(r.isFailed()).isTrue();
        assertThat(r.getFailureReason()).isEqualTo("写入流程步骤记录失败: db down");
        verify(stepSignUserRepository, never()).insert(any(StepSignUser.class));
    }

    @Test
    @DisplayName("initStartStep：手动发起待办人=发起人，同人双写 sortNo 连续、版本锁取 ctx、回填 currentStep")
    void 手动发起同人双写与回填() {
        mockRuntimeTask();

        WorkflowStartStepApplicationService.StartStepResult r = service.initStartStep(ctx().build());

        assertThat(r.isWritten()).isTrue();
        assertThat(r.getAssigneeUsers()).containsExactly("1001");

        ArgumentCaptor<InstStep> stepCaptor = ArgumentCaptor.forClass(InstStep.class);
        verify(instStepQueryRepository).insert(stepCaptor.capture());
        InstStep step = stepCaptor.getValue();
        assertThat(step.getInstId()).isEqualTo(INST_ID);
        assertThat(step.getProcId()).isEqualTo("mk:3:dep");
        assertThat(step.getStepId()).isEqualTo("s1");
        assertThat(step.getStepName()).isEqualTo("步骤1");
        assertThat(step.getSortNo()).isEqualTo(1);
        assertThat(step.getDealUser()).isEqualTo("1001");
        assertThat(step.getDelFlag()).isZero();
        assertThat(step.getStepInstanceId()).hasSize(32);

        ArgumentCaptor<StepSignUser> signCaptor = ArgumentCaptor.forClass(StepSignUser.class);
        verify(stepSignUserRepository, times(2)).insert(signCaptor.capture());
        List<StepSignUser> rows = signCaptor.getAllValues();
        assertThat(rows.get(0).getUserType()).isEqualTo(1);
        assertThat(rows.get(0).getSortNo()).isEqualTo(1);
        assertThat(rows.get(1).getUserType()).isEqualTo(2);
        assertThat(rows.get(1).getSortNo()).isEqualTo(2);
        for (StepSignUser row : rows) {
            assertThat(row.getInstid()).isEqualTo(INST_ID);
            assertThat(row.getStepid()).isEqualTo("s1");
            assertThat(row.getTaskId()).isEqualTo("t1");
            assertThat(row.getUserId()).isEqualTo("1001");
            assertThat(row.getDealStatus()).isZero();
            assertThat(row.getShowStatus()).isEqualTo(1);
            assertThat(row.getProcVersion()).isEqualTo(5);
            assertThat(row.getModelId()).isEqualTo("m-1");
        }

        ArgumentCaptor<InstInfo> instCaptor = ArgumentCaptor.forClass(InstInfo.class);
        verify(instInfoRepository, times(1)).updateById(instCaptor.capture());
        InstInfo updated = instCaptor.getValue();
        assertThat(updated.getCurrentStepId()).isEqualTo("s1");
        assertThat(updated.getCurrentStepName()).isEqualTo("步骤1");
        assertThat(updated.getTaskid()).isEqualTo("t1");
        assertThat(updated.getStepid()).isEqualTo("s1");
        assertThat(updated.getModelid()).isEqualTo("m-1");
        assertThat(updated.getProcVersion()).isEqualTo(5);
        assertThat(updated.getUpdateTime()).isNotNull();
        verify(processInstanceSnapshotService).persistStartSnapshot(INST_ID);
    }

    @Test
    @DisplayName("initStartStep：待办全部写入失败 failed 文案逐字「首个步骤待办全部写入失败」")
    void 待办全部写入失败文案() {
        mockRuntimeTask();
        when(stepSignUserRepository.insert(any(StepSignUser.class))).thenThrow(new RuntimeException("dup"));

        WorkflowStartStepApplicationService.StartStepResult r = service.initStartStep(ctx().build());

        assertThat(r.isFailed()).isTrue();
        assertThat(r.getFailureReason()).isEqualTo("首个步骤待办全部写入失败");
        verify(instInfoRepository, never()).updateById(any(InstInfo.class));
    }

    @Test
    @DisplayName("initStartStep：附加操作变量覆盖首步人员，优先级高于手动发起的发起人")
    void 附加操作覆盖首步人员() {
        mockRuntimeTask();

        WorkflowStartStepApplicationService.StartStepResult r = service.initStartStep(
                ctx().variables(Map.of(WorkflowStartStepApplicationService.APPEND_FUN_ASSIGNEE_VAR, "u9,u8")).build());

        assertThat(r.getAssigneeUsers()).containsExactly("u9", "u8");
        ArgumentCaptor<StepSignUser> captor = ArgumentCaptor.forClass(StepSignUser.class);
        verify(stepSignUserRepository, times(4)).insert(captor.capture());
        assertThat(captor.getAllValues().get(0).getUserId()).isEqualTo("u9");
        assertThat(captor.getAllValues().get(0).getUserType()).isEqualTo(1);
        assertThat(captor.getAllValues().get(2).getUserId()).isEqualTo("u9");
        assertThat(captor.getAllValues().get(2).getUserType()).isEqualTo(2);
    }

    @Test
    @DisplayName("initStartStep：外部发起按步骤配置解析主办/经办，统一解析入口同口径")
    void 外部发起按配置解析人员() {
        mockRuntimeTask();
        when(stepApproverResolver.loadUserConfigJson("m-1", 5, "s1"))
                .thenReturn("{\"sponsorList\":[{\"sponsorUserGroup\":\"user\",\"sponsor\":[{\"id\":\"u1\"}]}],"
                        + "\"participantList\":[{\"partnerUserGroup\":\"user\",\"participants\":[{\"id\":\"u2\"}]}]}");
        when(stepUserConfigResolveService.resolveItem(any(), eq("sponsorUserGroup"), eq("sponsor"), any()))
                .thenReturn(List.of("u1"));
        when(stepUserConfigResolveService.resolveItem(any(), eq("partnerUserGroup"), eq("participants"), any()))
                .thenReturn(List.of("u2"));

        WorkflowStartStepApplicationService.StartStepResult r = service.initStartStep(
                ctx().startMode(StartMode.EXTERNAL_START).build());

        assertThat(r.isWritten()).isTrue();
        assertThat(r.getAssigneeUsers()).containsExactly("u1", "u2");
    }

    @Test
    @DisplayName("initStartStep：外部发起无审批人 → failed 文案含「初始化首个步骤失败: 」前缀与原文案")
    void 外部发起无审批人失败文案() {
        mockRuntimeTask();
        when(stepApproverResolver.loadUserConfigJson("m-1", 5, "s1"))
                .thenThrow(WorkflowBusinessException.stepHasNoApprover("s1"));

        WorkflowStartStepApplicationService.StartStepResult r = service.initStartStep(
                ctx().startMode(StartMode.EXTERNAL_START).build());

        assertThat(r.isFailed()).isTrue();
        assertThat(r.getFailureReason()).isEqualTo(
                "初始化首个步骤失败: 步骤未配置审批人：stepId=s1。请在流程设计器配置主办人/经办人");
    }

    @Test
    @DisplayName("启动快照：version 表命中且实例快照为空 → 全部快照字段冻结并补 procDefinitionDbId")
    void 启动快照冻结version表() {
        mockRuntimeTask();
        ProcessDefinitionVersion version = new ProcessDefinitionVersion();
        version.setId(77L);
        version.setStepSettingsSnapshot("[{\"step\":\"s1\"}]");
        version.setFormConfigsSnapshot("{\"f\":1}");
        version.setButtonConfigsSnapshot("{\"b\":1}");
        version.setParticipantRulesSnapshot("{\"p\":1}");
        version.setTimingRulesSnapshot("{\"t\":1}");
        version.setGuideConfigSnapshot("{\"g\":1}");
        version.setBpmnXmlSnapshot("<xml/>");
        version.setSnapshotHash("hash-1");
        when(processDefinitionVersionRepository.findByKeyAndVersion("mk", 3)).thenReturn(Optional.of(version));

        WorkflowStartStepApplicationService.StartStepResult r = service.initStartStep(
                ctx().procVersion(null).build());

        assertThat(r.isWritten()).isTrue();
        ArgumentCaptor<InstInfo> captor = ArgumentCaptor.forClass(InstInfo.class);
        verify(instInfoRepository, times(2)).updateById(captor.capture());
        InstInfo frozen = captor.getAllValues().get(1);
        assertThat(frozen.getSnapshotStepSettings()).isEqualTo("[{\"step\":\"s1\"}]");
        assertThat(frozen.getSnapshotFormConfig()).isEqualTo("{\"f\":1}");
        assertThat(frozen.getSnapshotButtonConfig()).isEqualTo("{\"b\":1}");
        assertThat(frozen.getSnapshotParticipantRules()).isEqualTo("{\"p\":1}");
        assertThat(frozen.getSnapshotTimingRules()).isEqualTo("{\"t\":1}");
        assertThat(frozen.getSnapshotGuideConfig()).isEqualTo("{\"g\":1}");
        assertThat(frozen.getBpmnXmlSnapshot()).isEqualTo("<xml/>");
        assertThat(frozen.getSnapshotHash()).isEqualTo("hash-1");
        assertThat(frozen.getProcDefinitionDbId()).isEqualTo(77L);
        assertThat(frozen.getUpdateTime()).isNotNull();
    }

    @Test
    @DisplayName("启动快照：实例快照字段均已存在 → 不覆盖（仅 currentStep 回填一次 updateById）")
    void 启动快照已有不覆盖() {
        InstInfo po = instPo();
        po.setSnapshotStepSettings("old");
        po.setSnapshotFormConfig("old");
        po.setSnapshotButtonConfig("old");
        po.setSnapshotParticipantRules("old");
        po.setSnapshotTimingRules("old");
        po.setSnapshotGuideConfig("old");
        po.setBpmnXmlSnapshot("old");
        po.setSnapshotHash("old");
        po.setProcVersion(3);
        po.setProcDefinitionDbId(66L);
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of());
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn("proc-001");
        EngineTask first = task("s1", "t1", "步骤1");
        when(flowableEngineGateway.listActiveTasksByInstanceId("proc-001")).thenReturn(List.of(first));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(po));
        ProcessDefinitionVersion version = new ProcessDefinitionVersion();
        version.setId(77L);
        version.setStepSettingsSnapshot("new");
        when(processDefinitionVersionRepository.findByKeyAndVersion("mk", 3)).thenReturn(Optional.of(version));

        service.initStartStep(ctx().build());

        verify(instInfoRepository, times(1)).updateById(any(InstInfo.class));
        assertThat(po.getSnapshotStepSettings()).isEqualTo("old");
        assertThat(po.getProcDefinitionDbId()).isEqualTo(66L);
    }

    @Test
    @DisplayName("启动快照：version 表无记录回退 BPMN XML 兜底；procVersion 空就地解析 proc_id 兜底")
    void 启动快照BPMN兜底与版本解析() {
        mockRuntimeTask();
        when(processDefinitionVersionRepository.findByKeyAndVersion("mk", 3)).thenReturn(Optional.empty());
        WorkflowModel model = WorkflowModel.builder().bpmnXml("<definitions/>").build();
        when(workflowModelRepository.findByModelKey("mk")).thenReturn(Optional.of(model));

        service.initStartStep(ctx().procVersion(null).modelId(null).build());

        ArgumentCaptor<InstInfo> captor = ArgumentCaptor.forClass(InstInfo.class);
        verify(instInfoRepository, times(2)).updateById(captor.capture());
        InstInfo backfilled = captor.getAllValues().get(0);
        assertThat(backfilled.getProcVersion()).isEqualTo(3);
        assertThat(backfilled.getModelid()).isNull();
        InstInfo snapshot = captor.getAllValues().get(1);
        assertThat(snapshot.getBpmnXmlSnapshot()).isEqualTo("<definitions/>");
    }

    @Test
    @DisplayName("resolveStartStepUsers：无 BPMN 模型返回空列表，不抛异常")
    void 解析首步人员无模型返回空() {
        when(workflowModelRepository.findByModelKey("mk")).thenReturn(Optional.empty());

        assertThat(service.resolveStartStepUsers("mk", "mk:3:dep", 3, "m-1", "1001")).isEmpty();
    }
}