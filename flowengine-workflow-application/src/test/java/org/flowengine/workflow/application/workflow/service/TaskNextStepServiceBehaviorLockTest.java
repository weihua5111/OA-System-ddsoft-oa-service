package org.flowengine.workflow.application.workflow.service;

import cn.hutool.extra.spring.SpringUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.application.workflow.dto.NextStepVO;
import org.flowengine.workflow.application.workflow.dto.OfficeGroupVO;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepUserConfigResolveService;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.EngineProcessDefinition;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link TaskNextStepService} 行为锁定测试（AD-002 第八批端口化先行）。
 *
 * <p>端口化前锁住现状：真实 taskId 纠错优先、step_sign_user 命中/按 guessedStepId 反查
 * （优先未办行、回填 task_id 失败吞掉）、Flowable 运行时/历史表兜底与 businessKey 反查、
 * procKey 引擎补齐、自动化条件过滤（命中/跨分支合成/失败降级）、快照 stepSetting 唯一数据源
 * 与三类人员解析、默认标志位缺省口径、handleType→noParticipantStrategy 映射、
 * noPopModel 归一 noDialog、BPMN 候选批量兜底、recordOnly 标记、自由提交候选 enrichment。
 * 端口化只允许替换注入类型，断言不得改动。
 * 第八批端口化后：mock 类型已换为 domain 端口（引擎读侧收敛为 EngineTask/EngineProcessDefinition
 * 投影，死私有方法 convertToStepUserVO(SysUserPO) 已删），断言与端口化前逐字一致。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("TaskNextStepService 行为锁定")
@Tag("dev")
class TaskNextStepServiceBehaviorLockTest {

    private static final String RAW_TASK = "Activity_raw_uuid16";
    private static final String REAL_TASK = "task-real-001";
    private static final String INST_ID = "inst-001";
    private static final String PROC_KEY = "leaveProcess";
    private static final String CURRENT_STEP = "Activity_current";
    private static final String NEXT_STEP = "Activity_next";
    private static final String LOGIN_USER = "1001";

    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private NextStepUserService nextStepUserService;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private TaskSupportService taskSupportService;
    @Mock
    private CollaborationGateService collaborationGateService;
    @Mock
    private AutomationRouteService automationRouteService;
    @Mock
    private StepUserConfigResolveService stepUserConfigResolveService;
    @Mock
    private UserResolveAppService userResolveAppService;

    private TaskNextStepService service;

    @BeforeEach
    void setUp() {
        service = new TaskNextStepService(flowableEngineGateway, instInfoRepository, nextStepUserService,
                new ObjectMapper(), stepSignUserRepository, taskSupportService, collaborationGateService,
                automationRouteService, stepUserConfigResolveService);
        when(taskSupportService.resolveRealTaskId(RAW_TASK, null)).thenReturn(REAL_TASK);
        when(taskSupportService.resolveLoginUserId()).thenReturn(LOGIN_USER);
        when(collaborationGateService.willRecordOnly(REAL_TASK, LOGIN_USER)).thenReturn(false);
    }

    private static StepSignUser signRow(String procKey, String instid, String stepid) {
        StepSignUser po = new StepSignUser();
        po.setId(7L);
        po.setProcKey(procKey);
        po.setInstid(instid);
        po.setStepid(stepid);
        return po;
    }

    private static InstInfo inst(String starter, String snapshot) {
        InstInfo po = new InstInfo();
        po.setInstId(INST_ID);
        po.setStarter(starter);
        po.setSnapshotStepSettings(snapshot);
        return po;
    }

    private static Map<String, Object> stepInfo(String stepId, String stepName) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("stepId", stepId);
        m.put("stepName", stepName);
        m.put("stepType", "userTask");
        return m;
    }

    private void stubSignRowHit() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK))
                .thenReturn(signRow(PROC_KEY, INST_ID, CURRENT_STEP));
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", null)));
    }

    // ==================== getNextSteps：任务定位 ====================

    @Test
    @DisplayName("下一节点: 先纠错真实 taskId 再按真实 id 读签收行")
    void 下一节点_先纠错再读签收行() {
        stubSignRowHit();

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        verify(taskSupportService).resolveRealTaskId(RAW_TASK, null);
        verify(stepSignUserRepository).findByTaskId(REAL_TASK);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStepId()).isEqualTo(NEXT_STEP);
        assertThat(result.get(0).getStepName()).isEqualTo("部门审批");
        assertThat(result.get(0).getStepType()).isEqualTo("userTask");
    }

    @Test
    @DisplayName("下一节点: 签收行缺失时按 guessedStepId 反查优先未办行并回填 taskId")
    void 下一节点_反查优先未办行并回填() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK)).thenReturn(null);
        when(taskSupportService.guessStepIdFromTaskId(REAL_TASK)).thenReturn(CURRENT_STEP);
        StepSignUser done = signRow(PROC_KEY, "inst-other", CURRENT_STEP);
        done.setDealStatus(1);
        StepSignUser pending = signRow(PROC_KEY, INST_ID, CURRENT_STEP);
        pending.setDealStatus(0);
        when(stepSignUserRepository.listByStepId(CURRENT_STEP)).thenReturn(List.of(done, pending));
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", null)));

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        ArgumentCaptor<StepSignUser> captor = ArgumentCaptor.forClass(StepSignUser.class);
        verify(stepSignUserRepository).updateById(captor.capture());
        assertThat(captor.getValue().getTaskId()).isEqualTo(REAL_TASK);
        assertThat(captor.getValue().getId()).isEqualTo(7L);
        assertThat(result).hasSize(1);
        verify(instInfoRepository).findByInstId(INST_ID);
    }

    @Test
    @DisplayName("下一节点: 反查全部已办时取首行")
    void 下一节点_反查全已办取首行() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK)).thenReturn(null);
        when(taskSupportService.guessStepIdFromTaskId(REAL_TASK)).thenReturn(CURRENT_STEP);
        StepSignUser first = signRow(PROC_KEY, INST_ID, CURRENT_STEP);
        first.setDealStatus(1);
        StepSignUser second = signRow(PROC_KEY, "inst-other", CURRENT_STEP);
        second.setDealStatus(1);
        when(stepSignUserRepository.listByStepId(CURRENT_STEP)).thenReturn(List.of(first, second));
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", null)));

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        assertThat(result).hasSize(1);
        verify(instInfoRepository).findByInstId(INST_ID);
    }

    @Test
    @DisplayName("下一节点: 回填 taskId 失败被吞掉不影响返回")
    void 下一节点_回填失败吞掉() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK)).thenReturn(null);
        when(taskSupportService.guessStepIdFromTaskId(REAL_TASK)).thenReturn(CURRENT_STEP);
        when(stepSignUserRepository.listByStepId(CURRENT_STEP))
                .thenReturn(List.of(signRow(PROC_KEY, INST_ID, CURRENT_STEP)));
        doThrow(new RuntimeException("update fail")).when(stepSignUserRepository).updateById(any(StepSignUser.class));
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", null)));

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("下一节点: 签收行彻底缺失时走引擎运行时表并反查 businessKey")
    void 下一节点_引擎运行时兜底_businessKey反查() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK)).thenReturn(null);
        when(taskSupportService.guessStepIdFromTaskId(REAL_TASK)).thenReturn(null);
        EngineTask fbTask = new EngineTask(REAL_TASK, null, null, null, "proc-123", null);
        when(flowableEngineGateway.findTaskById(REAL_TASK)).thenReturn(fbTask);
        when(flowableEngineGateway.findInstIdByProcInstId("proc-123")).thenReturn(INST_ID);
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", null)));

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        assertThat(result).hasSize(1);
        verify(instInfoRepository).findByInstId(INST_ID);
    }

    @Test
    @DisplayName("下一节点: businessKey 反查为空时回落 procInstId")
    void 下一节点_businessKey反查空_回落procInstId() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK)).thenReturn(null);
        when(taskSupportService.guessStepIdFromTaskId(REAL_TASK)).thenReturn(null);
        EngineTask fbTask = new EngineTask(REAL_TASK, null, null, null, "proc-123", null);
        when(flowableEngineGateway.findTaskById(REAL_TASK)).thenReturn(fbTask);
        when(flowableEngineGateway.findInstIdByProcInstId("proc-123")).thenReturn(null);
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId("proc-123")).thenReturn(Optional.of(inst("8888", null)));

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        assertThat(result).hasSize(1);
        verify(instInfoRepository).findByInstId("proc-123");
    }

    @Test
    @DisplayName("下一节点: 运行时未命中时查历史表（流程已结束）")
    void 下一节点_历史表兜底() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK)).thenReturn(null);
        when(taskSupportService.guessStepIdFromTaskId(REAL_TASK)).thenReturn(null);
        when(flowableEngineGateway.findTaskById(REAL_TASK)).thenReturn(null);
        EngineTask hist = new EngineTask(REAL_TASK, null, null, null, "proc-123", null);
        when(flowableEngineGateway.findHistoricTaskById(REAL_TASK)).thenReturn(hist);
        when(flowableEngineGateway.findInstIdByProcInstId("proc-123")).thenReturn(INST_ID);
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", null)));

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        assertThat(result).hasSize(1);
        verify(flowableEngineGateway).findHistoricTaskById(REAL_TASK);
    }

    @Test
    @DisplayName("下一节点: 所有定位途径都失败时返回空列表")
    void 下一节点_全缺失_返回空列表() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK)).thenReturn(null);
        when(taskSupportService.guessStepIdFromTaskId(REAL_TASK)).thenReturn(null);
        when(flowableEngineGateway.findTaskById(REAL_TASK)).thenReturn(null);
        when(flowableEngineGateway.findHistoricTaskById(REAL_TASK)).thenReturn(null);

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        assertThat(result).isEmpty();
        verify(flowableEngineGateway, never()).getNextStepInfosByTaskId(anyString(), any());
    }

    @Test
    @DisplayName("下一节点: procKey 缺失时按引擎流程定义补齐")
    void 下一节点_procKey引擎补齐() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK))
                .thenReturn(signRow(null, INST_ID, CURRENT_STEP));
        EngineTask fbTask = new EngineTask(REAL_TASK, null, null, null, null, "pd-1");
        when(flowableEngineGateway.findTaskById(REAL_TASK)).thenReturn(fbTask);
        when(flowableEngineGateway.findProcessDefinition("pd-1"))
                .thenReturn(new EngineProcessDefinition(PROC_KEY));
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", null)));
        when(flowableEngineGateway.getCandidateUsersBatch(anyList(), eq(PROC_KEY)))
                .thenReturn(Map.of(NEXT_STEP, List.of("5005")));

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        verify(flowableEngineGateway).findProcessDefinition("pd-1");
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getSponsorUserIds()).containsExactly("5005");
    }

    @Test
    @DisplayName("下一节点: 引擎无下一节点时返回空列表")
    void 下一节点_无下一节点_返回空列表() {
        stubSignRowHit();
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any())).thenReturn(List.of());

        assertThat(service.getNextSteps(RAW_TASK, Map.of())).isEmpty();
    }

    // ==================== getNextSteps：自动化条件 ====================

    @Test
    @DisplayName("下一节点: 自动化路由命中时只保留目标步骤")
    void 下一节点_自动化路由过滤() {
        stubSignRowHit();
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批"), stepInfo("Activity_other", "其他")));
        AutomationRouteService.RouteDecision route = new AutomationRouteService.RouteDecision();
        route.nextStepId = NEXT_STEP;
        when(automationRouteService.decide(INST_ID, CURRENT_STEP)).thenReturn(route);

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStepId()).isEqualTo(NEXT_STEP);
    }

    @Test
    @DisplayName("下一节点: 路由目标不在默认出线时合成单条目（stepName 以 stepId 兜底）")
    void 下一节点_跨分支合成单条目() {
        stubSignRowHit();
        AutomationRouteService.RouteDecision route = new AutomationRouteService.RouteDecision();
        route.nextStepId = "Activity_cross";
        when(automationRouteService.decide(INST_ID, CURRENT_STEP)).thenReturn(route);

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStepId()).isEqualTo("Activity_cross");
        assertThat(result.get(0).getStepName()).isEqualTo("Activity_cross");
        assertThat(result.get(0).getStepType()).isEqualTo("userTask");
    }

    @Test
    @DisplayName("下一节点: 自动化求值失败时降级返回默认下一步")
    void 下一节点_自动化失败降级() {
        stubSignRowHit();
        when(automationRouteService.decide(INST_ID, CURRENT_STEP)).thenThrow(new RuntimeException("eval fail"));

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStepId()).isEqualTo(NEXT_STEP);
    }

    // ==================== getNextSteps：人员与标志位 ====================

    @Test
    @DisplayName("下一节点: 快照 userConfig 解析三类人员并组装办公组与总数")
    void 下一节点_快照解析三类人员() {
        String snapshot = "[{\"stepId\":\"" + NEXT_STEP + "\",\"doc\":{\"userConfig\":{"
                + "\"sponsorList\":[{\"id\":\"1001\"}],\"participantList\":[{\"id\":\"2002\"}],"
                + "\"copyList\":[{\"id\":\"3003\"}]}}}]";
        when(stepSignUserRepository.findByTaskId(REAL_TASK))
                .thenReturn(signRow(PROC_KEY, INST_ID, CURRENT_STEP));
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", snapshot)));
        when(stepUserConfigResolveService.resolveList(any(), eq("sponsorUserGroup"), eq("sponsor"), any()))
                .thenReturn(List.of("1001"));
        when(stepUserConfigResolveService.resolveList(any(), eq("partnerUserGroup"), eq("participants"), any()))
                .thenReturn(List.of("2002"));
        when(stepUserConfigResolveService.resolveList(any(), eq("copyUserGroup"), eq("copy"), any()))
                .thenReturn(List.of("3003"));
        when(nextStepUserService.getOfficeGroupUsers(anyList()))
                .thenReturn(List.of(OfficeGroupVO.builder().id("d1").name("研发部").build()));
        when(collaborationGateService.willRecordOnly(REAL_TASK, LOGIN_USER)).thenReturn(true);

        try (MockedStatic<SpringUtil> spring = mockStatic(SpringUtil.class)) {
            spring.when(() -> SpringUtil.getBean(UserResolveAppService.class)).thenReturn(userResolveAppService);

            List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

            assertThat(result).hasSize(1);
            NextStepVO vo = result.get(0);
            assertThat(vo.getSponsorUserIds()).containsExactly("1001");
            assertThat(vo.getParticipantUserIds()).containsExactly("2002");
            assertThat(vo.getCopyUserIds()).containsExactly("3003");
            assertThat(vo.getSponsorsOffice()).hasSize(1);
            assertThat(vo.getTotalCandidateCount()).isEqualTo(3);
            assertThat(vo.isRecordOnly()).isTrue();

            ArgumentCaptor<UserResolveContext> ctxCaptor = ArgumentCaptor.forClass(UserResolveContext.class);
            verify(stepUserConfigResolveService).resolveList(any(), eq("sponsorUserGroup"), eq("sponsor"), ctxCaptor.capture());
            UserResolveContext ctx = ctxCaptor.getValue();
            assertThat(ctx.getInstId()).isEqualTo(INST_ID);
            assertThat(ctx.getStepId()).isEqualTo(CURRENT_STEP);
            assertThat(ctx.getStarterId()).isEqualTo("8888");
        }
    }

    @Test
    @DisplayName("下一节点: 无快照时默认标志位缺省口径逐字")
    void 下一节点_无快照_默认标志位() {
        stubSignRowHit();

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        NextStepVO vo = result.get(0);
        assertThat(vo.getDefaultStep()).isFalse();
        assertThat(vo.getShowSponsor()).isTrue();
        assertThat(vo.getShowParticipant()).isTrue();
        assertThat(vo.getShowCopyUser()).isTrue();
        assertThat(vo.getAllowSelectUser()).isTrue();
        assertThat(vo.getNoDialog()).isFalse();
        assertThat(vo.getAutoNextStep()).isFalse();
        assertThat(vo.getNoParticipantStrategy()).isEqualTo("alert");
        assertThat(vo.getCheckSponsor()).isTrue();
        assertThat(vo.getCheckParticipantUser()).isTrue();
        assertThat(vo.getCheckCopyUser()).isTrue();
        assertThat(vo.getSkip()).isNull();
        assertThat(vo.getHandleType()).isNull();
        assertThat(vo.getTotalCandidateCount()).isEqualTo(0);
        assertThat(vo.isRecordOnly()).isFalse();
    }

    @Test
    @DisplayName("下一节点: 快照缺失步骤名时以 stepId 兜底")
    void 下一节点_步骤名兜底() {
        stubSignRowHit();
        Map<String, Object> noName = new HashMap<>();
        noName.put("stepId", NEXT_STEP);
        noName.put("stepType", "userTask");
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any())).thenReturn(List.of(noName));

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        assertThat(result.get(0).getStepName()).isEqualTo(NEXT_STEP);
    }

    @Test
    @DisplayName("下一节点: handleType 映射策略且 noPopModel 归一 noDialog")
    void 下一节点_handleType映射与noPopModel归一() {
        String snapshot = "[{\"stepId\":\"" + NEXT_STEP + "\",\"doc\":{\"userConfig\":{"
                + "\"handleType\":\"4\",\"noPopModel\":true}}}]";
        when(stepSignUserRepository.findByTaskId(REAL_TASK))
                .thenReturn(signRow(PROC_KEY, INST_ID, CURRENT_STEP));
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", snapshot)));

        NextStepVO vo = service.getNextSteps(RAW_TASK, Map.of()).get(0);

        assertThat(vo.getHandleType()).isEqualTo("4");
        assertThat(vo.getNoParticipantStrategy()).isEqualTo("error");
        assertThat(vo.getNoDialog()).isTrue();
    }

    @Test
    @DisplayName("下一节点: 历史文本快照 userConfig 还原后解析")
    void 下一节点_文本快照还原解析() {
        String innerConfig = "{\\\"sponsorList\\\":[{\\\"id\\\":\\\"1001\\\"}]}";
        String snapshot = "[{\"stepId\":\"" + NEXT_STEP + "\",\"doc\":{\"userConfig\":\"" + innerConfig + "\"}}]";
        when(stepSignUserRepository.findByTaskId(REAL_TASK))
                .thenReturn(signRow(PROC_KEY, INST_ID, CURRENT_STEP));
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", snapshot)));
        when(stepUserConfigResolveService.resolveList(any(), eq("sponsorUserGroup"), eq("sponsor"), any()))
                .thenReturn(List.of("1001"));
        when(nextStepUserService.getOfficeGroupUsers(anyList()))
                .thenReturn(List.of(OfficeGroupVO.builder().id("d1").build()));

        try (MockedStatic<SpringUtil> spring = mockStatic(SpringUtil.class)) {
            spring.when(() -> SpringUtil.getBean(UserResolveAppService.class)).thenReturn(userResolveAppService);

            NextStepVO vo = service.getNextSteps(RAW_TASK, Map.of()).get(0);

            assertThat(vo.getSponsorUserIds()).containsExactly("1001");
        }
    }

    @Test
    @DisplayName("下一节点: BPMN 兜底候选按流程定义批量取一次")
    void 下一节点_BPMN兜底批量取一次() {
        stubSignRowHit();
        when(flowableEngineGateway.getNextStepInfosByTaskId(eq(REAL_TASK), any()))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批"), stepInfo("Activity_other", "其他")));
        when(flowableEngineGateway.getCandidateUsersBatch(anyList(), eq(PROC_KEY)))
                .thenReturn(Map.of(NEXT_STEP, List.of("5005")));

        List<NextStepVO> result = service.getNextSteps(RAW_TASK, Map.of());

        ArgumentCaptor<List<String>> stepIdsCaptor = ArgumentCaptor.forClass(List.class);
        verify(flowableEngineGateway).getCandidateUsersBatch(stepIdsCaptor.capture(), eq(PROC_KEY));
        assertThat(stepIdsCaptor.getValue()).containsExactly(NEXT_STEP, "Activity_other");
        assertThat(result.get(0).getSponsorUserIds()).containsExactly("5005");
        assertThat(result.get(0).getTotalCandidateCount()).isEqualTo(1);
        assertThat(result.get(1).getSponsorUserIds()).isEmpty();
    }

    @Test
    @DisplayName("下一节点: Map 兼容层键集与顺序逐字")
    void 下一节点_Map兼容层键集() {
        stubSignRowHit();

        List<Map<String, Object>> result = service.getNextStepsAsMap(RAW_TASK, Map.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).keySet()).containsExactly(
                "stepId", "stepName", "stepType", "defaultStep",
                "showSponsor", "showParticipant", "showCopyUser", "allowSelectUser",
                "noDialog", "autoNextStep", "noParticipantStrategy",
                "checkSponsor", "checkParticipantUser", "checkCopyUser",
                "skip", "handleType",
                "sponsorsOffice", "participantsOffice", "copyUserOffice",
                "sponsorUserIds", "participantUserIds", "copyUserIds", "totalCandidateCount");
    }

    // ==================== getAllSubmitableSteps ====================

    @Test
    @DisplayName("自由提交: 纠错后签收行不存在时返回空列表")
    void 自由提交_任务不存在_返回空列表() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK)).thenReturn(null);

        assertThat(service.getAllSubmitableSteps(RAW_TASK)).isEmpty();
        verify(flowableEngineGateway, never()).getAllUserTasksByTaskId(anyString());
    }

    @Test
    @DisplayName("自由提交: 候选步骤 enrichment 字段与人员总数")
    void 自由提交_enrichment字段与人员() {
        String snapshot = "[{\"stepId\":\"" + NEXT_STEP + "\",\"doc\":{\"userConfig\":{"
                + "\"sponsorList\":[{\"id\":\"1001\"}],\"showSponsor\":false}}}]";
        when(stepSignUserRepository.findByTaskId(REAL_TASK))
                .thenReturn(signRow(PROC_KEY, INST_ID, CURRENT_STEP));
        when(flowableEngineGateway.getAllUserTasksByTaskId(REAL_TASK))
                .thenReturn(List.of(stepInfo(NEXT_STEP, "部门审批")));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst("8888", snapshot)));
        when(stepUserConfigResolveService.resolveList(any(), eq("sponsorUserGroup"), eq("sponsor"), any()))
                .thenReturn(List.of("1001"));
        when(nextStepUserService.getOfficeGroupUsers(anyList()))
                .thenReturn(List.of(OfficeGroupVO.builder().id("d1").build()));

        try (MockedStatic<SpringUtil> spring = mockStatic(SpringUtil.class)) {
            spring.when(() -> SpringUtil.getBean(UserResolveAppService.class)).thenReturn(userResolveAppService);

            List<Map<String, Object>> result = service.getAllSubmitableSteps(RAW_TASK);

            assertThat(result).hasSize(1);
            Map<String, Object> enriched = result.get(0);
            assertThat(enriched.get("stepId")).isEqualTo(NEXT_STEP);
            assertThat(enriched.get("showSponsor")).isEqualTo(false);
            assertThat(enriched.get("showParticipant")).isEqualTo(true);
            assertThat(enriched.get("showCopyUser")).isEqualTo(true);
            assertThat(enriched.get("allowSelectUser")).isEqualTo(true);
            assertThat(enriched.get("noDialog")).isEqualTo(false);
            assertThat(enriched.get("noParticipantStrategy")).isEqualTo("alert");
            assertThat(enriched.get("sponsorUserIds")).isEqualTo(List.of("1001"));
            assertThat(enriched.get("totalCandidateCount")).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("自由提交: 引擎异常被吞掉返回空列表")
    void 自由提交_异常吞掉返回空列表() {
        when(stepSignUserRepository.findByTaskId(REAL_TASK))
                .thenReturn(signRow(PROC_KEY, INST_ID, CURRENT_STEP));
        when(flowableEngineGateway.getAllUserTasksByTaskId(REAL_TASK))
                .thenThrow(new RuntimeException("engine down"));

        assertThat(service.getAllSubmitableSteps(RAW_TASK)).isEmpty();
    }
}