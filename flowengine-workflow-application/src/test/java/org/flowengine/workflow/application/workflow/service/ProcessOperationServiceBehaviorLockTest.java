package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ProcessBackDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessCCDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessUrgeDTO;
import org.flowengine.workflow.application.workflow.vo.InstBackVO;
import org.flowengine.workflow.application.workflow.vo.InstCCVO;
import org.flowengine.workflow.application.workflow.vo.InstUrgeVO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstBack;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.instance.InstFavorite;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstRelatedData;
import org.flowengine.workflow.domain.model.instance.InstTimingSubmit;
import org.flowengine.workflow.domain.model.instance.InstUrge;
import org.flowengine.workflow.domain.model.subscription.WfSubscribe;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.InstBackRepository;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstFavoriteRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstRelatedDataRepository;
import org.flowengine.workflow.domain.repository.InstTimingSubmitRepository;
import org.flowengine.workflow.domain.repository.InstUrgeRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstBackPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessOperationService} 行为锁定测试（AD-002 第十三批）。
 *
 * <p>锁定面：退回链路的五段异常文案与校验顺序、{@code rejectTask} 三实参的既有顺序
 * （现网把 toStepId 传给了 reason 形参，属既有口径，端口化时逐字保留不得顺手修正）、
 * 退回记录七字段与实例状态 5、会签人写入条件；催办/抄送的登录态取值与批量写口径；
 * 三张查询表转 VO 的字段映射（MapStruct 真实转换器参与断言）；概况与步骤信息里
 * {@code getProcName/getStepName/getTitle/getOpinion/getDealResult} 兼容 getter 的实际产出
 * （兼容 getter 恒 null 的口径也一并钉住）；收藏/订阅/联动的幂等与校验顺序；
 * 评分的异常文案与取值回退顺序；相关数据的载荷 JSON 与零行抛错；定时提交的双写行数分支。
 *
 * <p>本批只换 mock 边界、不改任何断言：改接后同一批断言平移到端口边界上。
 * 未收口而保留 Mapper 直连的四条读侧/写侧（退回历史、抄送三查询、会签人 insert、
 * 意见评分）仍在 Mapper 边界断言，与本批端口化范围一一对应。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessOperationService 行为锁定（退回/催办/抄送/收藏/订阅/评分/相关数据）")
@Tag("dev")
class ProcessOperationServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final String TASK_ID = "task-001";
    private static final String OPERATOR = "u-1001";

    @Mock
    private InstBackRepository instBackRepository;
    @Mock
    private InstBackMapper instBackMapper;
    @Mock
    private InstUrgeRepository instUrgeRepository;
    @Mock
    private InstCcRepository instCcRepository;
    @Mock
    private InstCCMapper instCCMapper;
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private TaskSupportService taskSupportService;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private StepSignUserMapper stepSignUserMapper;
    @Mock
    private InstFavoriteRepository instFavoriteRepository;
    @Mock
    private WfSubscribeRepository wfSubscribeRepository;
    @Mock
    private InstRelatedDataRepository instRelatedDataRepository;
    @Mock
    private InstTimingSubmitRepository instTimingSubmitRepository;
    @Mock
    private OpinionMapper opinionMapper;

    private ProcessOperationService service;

    /** 显式按声明顺序构造：端口化换边界时编译期即暴露漏改，不靠 @InjectMocks 静默注入 null。 */
    @BeforeEach
    void setUp() {
        service = new ProcessOperationService(
                instBackRepository, instBackMapper, instUrgeRepository, instCcRepository, instCCMapper,
                flowableEngineGateway, taskSupportService, instInfoRepository, stepSignUserRepository,
                stepSignUserMapper, instFavoriteRepository, wfSubscribeRepository, instRelatedDataRepository,
                instTimingSubmitRepository, opinionMapper);
    }

    // ==================== 夹具 ====================

    private static InstInfo inst(Integer deleteStatus, Integer status) {
        InstInfo po = new InstInfo();
        po.setInstId(INST_ID);
        po.setDeleteStatus(deleteStatus);
        po.setStatus(status);
        po.setProcId("leave:1:dep");
        po.setProcessName("请假流程");
        po.setName("出差申请单");
        po.setCurrentStepName("部门审批");
        po.setStepid("step-cur");
        po.setTaskid(TASK_ID);
        po.setStarter(OPERATOR);
        po.setBusinessKey("bk-1");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0, 0));
        return po;
    }

    private static ProcessBackDTO backDto(String fromStepId, String toStepId, String toUserId, String opinion) {
        ProcessBackDTO dto = new ProcessBackDTO();
        dto.setInstId(INST_ID);
        dto.setFromStepId(fromStepId);
        dto.setToStepId(toStepId);
        dto.setToUserId(toUserId);
        dto.setOpinion(opinion);
        dto.setFromUserId("dto-fake-user");
        return dto;
    }

    /** 打通退回前置校验：实例/登录态/引擎任务/办理人授权全通过。 */
    private void stubBackGuardsPass() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(0, 1)));
        when(taskSupportService.resolveLoginUserId()).thenReturn(OPERATOR);
        when(flowableEngineGateway.findTaskById(TASK_ID))
                .thenReturn(new EngineTask(TASK_ID, "step-cur", OPERATOR, "部门审批", "pi-1", "leave:1:dep"));
        when(taskSupportService.isAuthorizedTaskHandler(TASK_ID, OPERATOR, OPERATOR)).thenReturn(true);
    }

    private static StepSignUser sign(String taskId, String stepId, Integer dealStatus) {
        StepSignUser row = new StepSignUser();
        row.setInstid(INST_ID);
        row.setStepid(stepId);
        row.setTaskId(taskId);
        row.setUserId(OPERATOR);
        row.setDealStatus(dealStatus);
        row.setDealTime(LocalDateTime.of(2026, 12, 2, 10, 0, 0));
        return row;
    }

    // ==================== backProcess ====================

    @Test
    @DisplayName("退回：实例不存在抛「流程实例不存在」且不碰引擎与登录态")
    void 退回实例不存在() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.backProcess(backDto("step-cur", "step-prev", "u-2", "不同意")))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");
        verifyNoInteractions(flowableEngineGateway, taskSupportService, instBackRepository);
    }

    @Test
    @DisplayName("退回：实例无当前任务ID抛「当前没有进行中的任务」，早于登录态解析")
    void 退回无进行中任务() {
        InstInfo po = inst(0, 1);
        po.setTaskid(null);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(po));

        assertThatThrownBy(() -> service.backProcess(backDto(null, "step-prev", null, null)))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("当前没有进行中的任务");
        verifyNoInteractions(taskSupportService);
    }

    @Test
    @DisplayName("退回：登录态缺失抛「无法识别当前操作人，禁止退回」（空白串同样拦截）")
    void 退回登录态缺失() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(0, 1)));
        when(taskSupportService.resolveLoginUserId()).thenReturn("  ");

        assertThatThrownBy(() -> service.backProcess(backDto(null, "step-prev", null, null)))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("无法识别当前操作人，禁止退回");
        verifyNoInteractions(flowableEngineGateway);
    }

    @Test
    @DisplayName("退回：引擎任务不存在抛「任务不存在或已完成: {taskId}」")
    void 退回引擎任务不存在() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(0, 1)));
        when(taskSupportService.resolveLoginUserId()).thenReturn(OPERATOR);
        when(flowableEngineGateway.findTaskById(TASK_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.backProcess(backDto(null, "step-prev", null, null)))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务不存在或已完成: " + TASK_ID);
    }

    @Test
    @DisplayName("退回：非办理人抛「无权退回：当前用户不是该任务办理人」且不写库")
    void 退回越权拦截() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(0, 1)));
        when(taskSupportService.resolveLoginUserId()).thenReturn(OPERATOR);
        when(flowableEngineGateway.findTaskById(TASK_ID))
                .thenReturn(new EngineTask(TASK_ID, "step-cur", "other", "部门审批", "pi-1", "leave:1:dep"));
        when(taskSupportService.isAuthorizedTaskHandler(TASK_ID, OPERATOR, "other")).thenReturn(false);

        assertThatThrownBy(() -> service.backProcess(backDto(null, "step-prev", null, null)))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("无权退回：当前用户不是该任务办理人");
        verifyNoInteractions(instBackRepository);
    }

    @Test
    @DisplayName("退回：rejectTask 实参顺序逐字锁定（toStepId 落在 reason 形参位）、记录七字段、状态置5、会签人写入")
    void 退回主链路() {
        stubBackGuardsPass();

        service.backProcess(backDto("step-cur", "step-prev", "u-2", "材料不全"));

        // 既有口径：FlowableEngineGateway#rejectTask(taskId, reason, targetStepId)，
        // 本调用把 toStepId 传给 reason、把文案传给 targetStepId，端口化后顺序保持不变
        verify(flowableEngineGateway).rejectTask(TASK_ID, "step-prev", "流程退回: 材料不全");

        ArgumentCaptor<InstBack> back = ArgumentCaptor.forClass(InstBack.class);
        verify(instBackRepository).insert(back.capture());
        assertThat(back.getValue().getInstId()).isEqualTo(INST_ID);
        assertThat(back.getValue().getFromStepId()).isEqualTo("step-cur");
        assertThat(back.getValue().getFromUserId()).isEqualTo(OPERATOR);
        assertThat(back.getValue().getToStepId()).isEqualTo("step-prev");
        assertThat(back.getValue().getToUserId()).isEqualTo("u-2");
        assertThat(back.getValue().getOpinion()).isEqualTo("材料不全");
        assertThat(back.getValue().getBackTime()).isNotNull();
        // DTO 的 fromUserId 不采信
        assertThat(back.getValue().getFromUserId()).isNotEqualTo("dto-fake-user");

        verify(instInfoRepository).updateStatus(INST_ID, 5);

        ArgumentCaptor<StepSignUserPO> signUser = ArgumentCaptor.forClass(StepSignUserPO.class);
        verify(stepSignUserMapper).insert(signUser.capture());
        assertThat(signUser.getValue().getStepid()).isEqualTo("step-prev");
        assertThat(signUser.getValue().getInstid()).isEqualTo(INST_ID);
        assertThat(signUser.getValue().getUserId()).isEqualTo("u-2");
        assertThat(signUser.getValue().getUserType()).isEqualTo(1);
        assertThat(signUser.getValue().getDealStatus()).isZero();
        assertThat(signUser.getValue().getCreateTime()).isNotNull();
    }

    @Test
    @DisplayName("退回：引擎驳回抛异常仅记日志，退回记录与状态 5 仍照写；无 toUserId 不写会签")
    void 退回引擎异常仍落库() {
        stubBackGuardsPass();
        doThrow(new IllegalStateException("engine down")).when(flowableEngineGateway)
                .rejectTask(anyString(), any(), any());

        service.backProcess(backDto(null, "step-prev", "", null));

        verify(instBackRepository).insert(any(InstBack.class));
        verify(instInfoRepository).updateStatus(INST_ID, 5);
        verify(stepSignUserMapper, never()).insert(any(StepSignUserPO.class));
    }

    @Test
    @DisplayName("退回：fromStepId 缺省回落实例 stepid；opinion 为空时文案为「流程退回: 」")
    void 退回步骤回落与空意见文案() {
        stubBackGuardsPass();

        service.backProcess(backDto(null, "step-prev", null, null));

        ArgumentCaptor<InstBack> back = ArgumentCaptor.forClass(InstBack.class);
        verify(instBackRepository).insert(back.capture());
        assertThat(back.getValue().getFromStepId()).isEqualTo("step-cur");
        assertThat(back.getValue().getOpinion()).isNull();
        verify(flowableEngineGateway).rejectTask(TASK_ID, "step-prev", "流程退回: ");
    }

    // ==================== backToPreviousStep ====================

    @Test
    @DisplayName("退回到上一步：任务不存在抛「任务不存在: {taskId}」且不调引擎")
    void 退回到上一步任务不存在() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.backToPreviousStep(TASK_ID, "op", OPERATOR))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务不存在: " + TASK_ID);
        verifyNoInteractions(flowableEngineGateway, instBackRepository);
    }

    @Test
    @DisplayName("退回到上一步：无可驳回步骤时只调引擎驳回，不写退回记录也不改状态")
    void 退回到上一步无可选步骤() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(sign(TASK_ID, "step-cur", 0));
        when(flowableEngineGateway.getRejectableSteps(TASK_ID)).thenReturn(List.of());

        service.backToPreviousStep(TASK_ID, "op", OPERATOR);

        verify(flowableEngineGateway).rejectToPreviousStep(TASK_ID, "op");
        verifyNoInteractions(instBackRepository, instInfoRepository);
    }

    @Test
    @DisplayName("退回到上一步：取首条候选步骤的 stepId/assignee 写退回记录并把状态置 5")
    void 退回到上一步写记录与状态() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(sign(TASK_ID, "step-cur", 0));
        Map<String, Object> second = new HashMap<>();
        second.put("stepId", "step-x");
        second.put("assignee", "u-x");
        Map<String, Object> first = new HashMap<>();
        first.put("stepId", "step-prev");
        first.put("assignee", "u-prev");
        when(flowableEngineGateway.getRejectableSteps(TASK_ID)).thenReturn(List.of(first, second));

        service.backToPreviousStep(TASK_ID, "回退", "u-9");

        ArgumentCaptor<InstBack> back = ArgumentCaptor.forClass(InstBack.class);
        verify(instBackRepository).insert(back.capture());
        assertThat(back.getValue().getInstId()).isEqualTo(INST_ID);
        assertThat(back.getValue().getFromStepId()).isEqualTo("step-cur");
        assertThat(back.getValue().getFromUserId()).isEqualTo("u-9");
        assertThat(back.getValue().getToStepId()).isEqualTo("step-prev");
        assertThat(back.getValue().getToUserId()).isEqualTo("u-prev");
        assertThat(back.getValue().getOpinion()).isEqualTo("回退");
        verify(instInfoRepository).updateStatus(INST_ID, 5);
    }

    // ==================== 查询三表转 VO ====================

    @Test
    @DisplayName("退回记录查询：PO→VO 按同名字段平移，七个 ignore 目标（含 createTime）保持 null")
    void 退回记录转VO() {
        InstBackPO po = new InstBackPO();
        po.setId(7L);
        po.setInstId(INST_ID);
        po.setFromStepId("step-cur");
        po.setToStepId("step-prev");
        po.setOpinion("ok");
        po.setBackTime(LocalDateTime.of(2026, 12, 3, 8, 0, 0));
        po.setCreateTime(LocalDateTime.of(2026, 12, 3, 8, 0, 1));
        when(instBackMapper.selectByInstId(INST_ID)).thenReturn(List.of(po));

        List<InstBackVO> list = service.getBackHistory(INST_ID);

        assertThat(list).hasSize(1);
        InstBackVO vo = list.get(0);
        assertThat(vo.getId()).isEqualTo(7L);
        assertThat(vo.getInstId()).isEqualTo(INST_ID);
        assertThat(vo.getFromStepId()).isEqualTo("step-cur");
        assertThat(vo.getToStepId()).isEqualTo("step-prev");
        assertThat(vo.getOpinion()).isEqualTo("ok");
        assertThat(vo.getBackTime()).isEqualTo(LocalDateTime.of(2026, 12, 3, 8, 0, 0));
        assertThat(vo.getCreateTime()).isNull();
        assertThat(vo.getBackId()).isNull();
        assertThat(vo.getProcId()).isNull();
        assertThat(vo.getStepId()).isNull();
        assertThat(vo.getBackUserId()).isNull();
        assertThat(vo.getBackUserName()).isNull();
    }

    @Test
    @DisplayName("催办：fromUserId 取登录态不采信 DTO；stepId/taskId 原样落库")
    void 催办取登录态() {
        when(taskSupportService.resolveLoginUserId()).thenReturn(OPERATOR);
        ProcessUrgeDTO dto = new ProcessUrgeDTO();
        dto.setInstId(INST_ID);
        dto.setStepId("step-1");
        dto.setTaskId(TASK_ID);
        dto.setToUserId("u-2");
        dto.setFromUserId("dto-fake-user");

        service.urgeProcess(dto);

        ArgumentCaptor<InstUrge> urge = ArgumentCaptor.forClass(InstUrge.class);
        verify(instUrgeRepository).insert(urge.capture());
        assertThat(urge.getValue().getFromUserId()).isEqualTo(OPERATOR);
        assertThat(urge.getValue().getInstId()).isEqualTo(INST_ID);
        assertThat(urge.getValue().getStepId()).isEqualTo("step-1");
        assertThat(urge.getValue().getTaskId()).isEqualTo(TASK_ID);
        assertThat(urge.getValue().getToUserId()).isEqualTo("u-2");
        assertThat(urge.getValue().getUrgeTime()).isNotNull();
    }

    @Test
    @DisplayName("催办记录与我的催办：两条查询分别走 findByInstId / findByUserId 并同口径转 VO")
    void 催办记录转VO() {
        InstUrge domain = new InstUrge();
        domain.setId(3L);
        domain.setInstId(INST_ID);
        domain.setStepId("step-1");
        domain.setMessage("请尽快处理");
        domain.setUrgeTime(LocalDateTime.of(2026, 12, 4, 9, 0, 0));
        when(instUrgeRepository.findByInstId(INST_ID)).thenReturn(List.of(domain));
        when(instUrgeRepository.findByUserId(OPERATOR)).thenReturn(List.of(domain));

        List<InstUrgeVO> byInst = service.getUrgeHistory(INST_ID);
        List<InstUrgeVO> byUser = service.getMyUrge(OPERATOR);

        assertThat(byInst).hasSize(1);
        assertThat(byUser).hasSize(1);
        for (InstUrgeVO vo : List.of(byInst.get(0), byUser.get(0))) {
            assertThat(vo.getId()).isEqualTo(3L);
            assertThat(vo.getInstId()).isEqualTo(INST_ID);
            assertThat(vo.getStepId()).isEqualTo("step-1");
            assertThat(vo.getMessage()).isEqualTo("请尽快处理");
            assertThat(vo.getUrgeTime()).isEqualTo(LocalDateTime.of(2026, 12, 4, 9, 0, 0));
            // 六个 ignore 目标列保持 null
            assertThat(vo.getUrgeId()).isNull();
            assertThat(vo.getProcId()).isNull();
            assertThat(vo.getUrgeUserId()).isNull();
            assertThat(vo.getUrgeUserName()).isNull();
            assertThat(vo.getTargetUserId()).isNull();
            assertThat(vo.getTargetUserName()).isNull();
        }
    }

    @Test
    @DisplayName("单用户催办：只写 instId/toUserId/fromUserId/urgeTime 四字段，其余保持 null")
    void 单用户催办() {
        service.urgeSingleUser(INST_ID, "u-2", "u-1");

        ArgumentCaptor<InstUrge> urge = ArgumentCaptor.forClass(InstUrge.class);
        verify(instUrgeRepository).insert(urge.capture());
        assertThat(urge.getValue().getInstId()).isEqualTo(INST_ID);
        assertThat(urge.getValue().getToUserId()).isEqualTo("u-2");
        assertThat(urge.getValue().getFromUserId()).isEqualTo("u-1");
        assertThat(urge.getValue().getUrgeTime()).isNotNull();
        assertThat(urge.getValue().getStepId()).isNull();
        assertThat(urge.getValue().getTaskId()).isNull();
    }

    @Test
    @DisplayName("抄送：目标为空时早退，既不解析登录态也不写库")
    void 抄送空目标早退() {
        ProcessCCDTO dto = new ProcessCCDTO();
        dto.setInstId(INST_ID);
        dto.setToUserIds(List.of());

        service.ccProcess(dto);

        verifyNoInteractions(taskSupportService, instCcRepository);
    }

    @Test
    @DisplayName("抄送：一次批量写入且逐条字段对齐（登录态作为发起人）")
    void 抄送批量写入() {
        when(taskSupportService.resolveLoginUserId()).thenReturn(OPERATOR);
        ProcessCCDTO dto = new ProcessCCDTO();
        dto.setInstId(INST_ID);
        dto.setStepId("step-1");
        dto.setTaskId(TASK_ID);
        dto.setToUserIds(List.of("a", "b"));

        service.ccProcess(dto);

        ArgumentCaptor<List<InstCc>> captor = ArgumentCaptor.forClass(List.class);
        verify(instCcRepository).insertBatch(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        assertThat(captor.getValue()).extracting(InstCc::getCcToUserId).containsExactly("a", "b");
        assertThat(captor.getValue()).allSatisfy(po -> {
            assertThat(po.getInstId()).isEqualTo(INST_ID);
            assertThat(po.getStepId()).isEqualTo("step-1");
            assertThat(po.getTaskId()).isEqualTo(TASK_ID);
            assertThat(po.getCcFormUserId()).isEqualTo(OPERATOR);
            assertThat(po.getReadStatus()).isZero();
            assertThat(po.getCcTime()).isNotNull();
        });
    }

    @Test
    @DisplayName("抄送三查询与标记已读：selectByUserId / selectUnreadByUserId / selectByInstId 口径与 VO 映射")
    void 抄送查询与标记已读() {
        InstCCPO po = new InstCCPO();
        po.setId(11L);
        po.setInstId(INST_ID);
        po.setStepId("step-1");
        po.setCcUserId("u-2");
        po.setOpinion("抄送说明");
        po.setCcTime(LocalDateTime.of(2026, 12, 5, 9, 0, 0));
        po.setReadTime(LocalDateTime.of(2026, 12, 5, 10, 0, 0));
        when(instCCMapper.selectByUserId(OPERATOR)).thenReturn(List.of(po));
        when(instCCMapper.selectUnreadByUserId(OPERATOR)).thenReturn(List.of());
        when(instCCMapper.selectByInstId(INST_ID)).thenReturn(List.of(po));

        List<InstCCVO> mine = service.getMyCC(OPERATOR);
        assertThat(service.getUnreadCC(OPERATOR)).isEmpty();
        List<InstCCVO> history = service.getCCHistory(INST_ID);

        assertThat(mine).hasSize(1);
        InstCCVO vo = mine.get(0);
        assertThat(vo.getId()).isEqualTo(11L);
        assertThat(vo.getInstId()).isEqualTo(INST_ID);
        assertThat(vo.getStepId()).isEqualTo("step-1");
        assertThat(vo.getCcUserId()).isEqualTo("u-2");
        assertThat(vo.getOpinion()).isEqualTo("抄送说明");
        assertThat(vo.getCcTime()).isEqualTo(LocalDateTime.of(2026, 12, 5, 9, 0, 0));
        assertThat(vo.getReadTime()).isEqualTo(LocalDateTime.of(2026, 12, 5, 10, 0, 0));
        assertThat(vo.getCcId()).isNull();
        assertThat(vo.getProcId()).isNull();
        assertThat(vo.getCcUserName()).isNull();
        assertThat(vo.getIsRead()).isNull();
        assertThat(history.get(0).getInstId()).isEqualTo(INST_ID);

        service.markCCAsRead(11L);
        verify(instCcRepository).markAsReadByCcId(11L);
    }

    // ==================== 概况 / 步骤信息 ====================

    @Test
    @DisplayName("流程概况：实例不存在抛「流程实例不存在: {id}」；兼容 getter 口径逐字（procName 取 name、title 取 name、stepName 取 currentStepName、startTime 取 createTime）")
    void 流程概况字段() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getProcessInstProfile(INST_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在: " + INST_ID);

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(0, 1)));
        Map<String, Object> profile = service.getProcessInstProfile(INST_ID);

        assertThat(profile).containsEntry("instId", INST_ID)
                .containsEntry("procId", "leave:1:dep")
                .containsEntry("procName", "出差申请单")
                .containsEntry("stepId", "step-cur")
                .containsEntry("stepName", "部门审批")
                .containsEntry("status", 1)
                .containsEntry("starter", OPERATOR)
                .containsEntry("businessKey", "bk-1")
                .containsEntry("title", "出差申请单")
                .containsEntry("startTime", LocalDateTime.of(2026, 12, 1, 9, 0, 0));

        // name 为空时 procName 回落 process_name
        InstInfo onlyProcess = inst(0, 1);
        onlyProcess.setName(null);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(onlyProcess));
        assertThat(service.getProcessInstProfile(INST_ID)).containsEntry("procName", "请假流程");
    }

    @Test
    @DisplayName("步骤处理信息：stepName 取 taskId、opinion 恒为兼容 null 列、totalCount 与行序一致")
    void 步骤处理信息() {
        when(stepSignUserRepository.listByInstId(INST_ID))
                .thenReturn(List.of(sign("task-a", "step-1", 0), sign("task-b", "step-2", 1)));

        Map<String, Object> result = service.getInstStepDealInfo(INST_ID);

        assertThat(result).containsKeys("steps", "totalCount");
        assertThat(result.get("totalCount")).isEqualTo(2);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> steps = (List<Map<String, Object>>) result.get("steps");
        assertThat(steps).hasSize(2);
        assertThat(steps.get(0))
                .containsEntry("stepId", "step-1")
                .containsEntry("stepName", "task-a")
                .containsEntry("userId", OPERATOR)
                .containsEntry("dealStatus", 0)
                .containsEntry("dealTime", LocalDateTime.of(2026, 12, 2, 10, 0, 0));
        // StepSignUserPO#getOpinion 是恒 null 的兼容 getter
        assertThat(steps.get(0)).containsEntry("opinion", null);
        assertThat(steps.get(0)).containsKey("opinion");
    }

    @Test
    @DisplayName("步骤处理结果：dealStatus 为 null 或 0 的行被过滤；dealResult 恒为兼容 null 列")
    void 步骤处理结果过滤() {
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(
                List.of(sign("task-a", "step-1", null), sign("task-b", "step-2", 0), sign("task-c", "step-3", 2)));

        Map<String, Object> result = service.getInstStepDealResult(INST_ID);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) result.get("results");
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0))
                .containsEntry("stepId", "step-3")
                .containsEntry("stepName", "task-c")
                .containsEntry("userId", OPERATOR)
                .containsEntry("dealResult", null)
                .containsEntry("dealTime", LocalDateTime.of(2026, 12, 2, 10, 0, 0));
        assertThat(result.get("totalCount")).isEqualTo(1);
    }

    @Test
    @DisplayName("监控日志：action 取 dealResult 兼容 null 列，time 取 dealTime，行序不变")
    void 监控日志映射() {
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of(sign("task-a", "step-1", 1)));

        List<Map<String, Object>> logs = service.getFlowLogList(INST_ID);

        assertThat(logs).hasSize(1);
        assertThat(logs.get(0))
                .containsEntry("stepId", "step-1")
                .containsEntry("stepName", "task-a")
                .containsEntry("userId", OPERATOR)
                .containsEntry("action", null)
                .containsEntry("time", LocalDateTime.of(2026, 12, 2, 10, 0, 0))
                .containsEntry("opinion", null);
        assertThat(logs.get(0)).containsKeys("action", "opinion");
    }

    // ==================== 收藏 / 订阅 / 联动 ====================

    @Test
    @DisplayName("收藏：instId→userId 的校验顺序，先报「流程实例ID不能为空」再报「用户ID不能为空」")
    void 收藏参数校验顺序() {
        assertThatThrownBy(() -> service.favoriteProcess(" ", OPERATOR))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例ID不能为空");
        verifyNoInteractions(instInfoRepository);

        assertThatThrownBy(() -> service.favoriteProcess(INST_ID, null))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("用户ID不能为空");
        verifyNoInteractions(instInfoRepository);
    }

    @Test
    @DisplayName("收藏：实例缺失或 deleteStatus>0 抛「流程实例不存在」；已收藏幂等返回且不写库")
    void 收藏存在性与幂等() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.favoriteProcess(INST_ID, OPERATOR))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2, 1)));
        assertThatThrownBy(() -> service.favoriteProcess(INST_ID, OPERATOR))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(0, 1)));
        when(instFavoriteRepository.existsByUserAndInst(OPERATOR, INST_ID)).thenReturn(true);
        service.favoriteProcess(INST_ID, OPERATOR);
        verify(instFavoriteRepository, never()).save(any(InstFavorite.class));
    }

    @Test
    @DisplayName("收藏：首次收藏写 userId/instId/createTime 三列；deleteStatus 为 null 视作未删除")
    void 收藏新建() {
        InstInfo po = inst(null, 1);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(po));
        when(instFavoriteRepository.existsByUserAndInst(OPERATOR, INST_ID)).thenReturn(false);

        service.favoriteProcess(INST_ID, OPERATOR);

        ArgumentCaptor<InstFavorite> saved = ArgumentCaptor.forClass(InstFavorite.class);
        verify(instFavoriteRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(OPERATOR);
        assertThat(saved.getValue().getInstId()).isEqualTo(INST_ID);
        assertThat(saved.getValue().getCreateTime()).isNotNull();
    }

    @Test
    @DisplayName("取消收藏：两段空参校验后幂等删除并原样透传（不判行数）")
    void 取消收藏() {
        assertThatThrownBy(() -> service.cancelFavoriteProcess(null, OPERATOR))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例ID不能为空");
        assertThatThrownBy(() -> service.cancelFavoriteProcess(INST_ID, " "))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("用户ID不能为空");

        service.cancelFavoriteProcess(INST_ID, OPERATOR);

        verify(instFavoriteRepository).deleteByUserAndInst(OPERATOR, INST_ID);
        verifyNoInteractions(instInfoRepository);
    }

    @Test
    @DisplayName("订阅：空参校验先于实例查询；实例缺失或 deleteStatus>0 抛「流程实例不存在」")
    void 订阅前置校验() {
        assertThatThrownBy(() -> service.flowSubscribe("", OPERATOR))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例ID不能为空");
        assertThatThrownBy(() -> service.flowSubscribe(INST_ID, ""))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("用户ID不能为空");
        verifyNoInteractions(instInfoRepository);

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(1, 1)));
        assertThatThrownBy(() -> service.flowSubscribe(INST_ID, OPERATOR))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");
        verifyNoInteractions(wfSubscribeRepository);
    }

    @Test
    @DisplayName("订阅：未命中查重时新建全字段订阅（32 位无横线 subscribeId、procName 走兼容 getter、delFlag=0）")
    void 订阅新建分支() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(0, 1)));
        when(wfSubscribeRepository.findByUserAndTarget(OPERATOR, "PROCESS_INST", null, INST_ID, "ACTIVE"))
                .thenReturn(null);

        Map<String, Object> result = service.flowSubscribe(INST_ID, OPERATOR);

        ArgumentCaptor<WfSubscribe> saved = ArgumentCaptor.forClass(WfSubscribe.class);
        verify(wfSubscribeRepository).insert(saved.capture());
        WfSubscribe po = saved.getValue();
        assertThat(po.getSubscribeId()).hasSize(32).doesNotContain("-");
        assertThat(po.getSubscribeType()).isEqualTo("PROCESS_INST");
        assertThat(po.getInstId()).isEqualTo(INST_ID);
        assertThat(po.getProcId()).isEqualTo("leave:1:dep");
        assertThat(po.getProcName()).isEqualTo("出差申请单");
        assertThat(po.getUserId()).isEqualTo(OPERATOR);
        assertThat(po.getUserName()).isEqualTo(OPERATOR);
        assertThat(po.getStatus()).isEqualTo("ACTIVE");
        assertThat(po.getNotifyTypes()).isEqualTo("IN_APP");
        assertThat(po.getSubscribeTime()).isNotNull();
        assertThat(po.getCreateTime()).isNotNull();
        assertThat(po.getUpdateTime()).isNotNull();
        assertThat(po.getDelFlag()).isZero();

        assertThat(result).containsEntry("subscribed", true)
                .containsEntry("userId", OPERATOR)
                .containsEntry("instId", INST_ID)
                .containsEntry("subscribeId", po.getSubscribeId());
    }

    @Test
    @DisplayName("订阅：命中既有订阅不重复写库，subscribeId 回读既有行")
    void 订阅幂等分支() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(0, 1)));
        WfSubscribe exists = new WfSubscribe();
        exists.setSubscribeId("sub-exist");
        when(wfSubscribeRepository.findByUserAndTarget(OPERATOR, "PROCESS_INST", null, INST_ID, "ACTIVE"))
                .thenReturn(exists);

        Map<String, Object> result = service.flowSubscribe(INST_ID, OPERATOR);

        verify(wfSubscribeRepository, never()).insert(any(WfSubscribe.class));
        assertThat(result).containsEntry("subscribeId", "sub-exist").containsEntry("subscribed", true);
    }

    @Test
    @DisplayName("联动按钮：两段空参校验、实例校验、status==1 才 canOperate/canClick 同值返回")
    void 联动按钮分支() {
        assertThatThrownBy(() -> service.linkButton(" ", "s", "b", OPERATOR))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例ID不能为空");
        assertThatThrownBy(() -> service.linkButton(INST_ID, "s", " ", OPERATOR))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("按钮标识不能为空");
        verifyNoInteractions(instInfoRepository);

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.linkButton(INST_ID, "s", "b", OPERATOR))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(0, 1)));
        assertThat(service.linkButton(INST_ID, "step-1", "submit", OPERATOR))
                .containsEntry("success", true)
                .containsEntry("buttonKey", "submit")
                .containsEntry("stepId", "step-1")
                .containsEntry("instId", INST_ID)
                .containsEntry("status", 1)
                .containsEntry("canOperate", true)
                .containsEntry("canClick", true);

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(0, 9)));
        assertThat(service.linkButton(INST_ID, null, "view", OPERATOR))
                .containsEntry("canOperate", false)
                .containsEntry("canClick", false)
                .containsEntry("stepId", null);

        InstInfo nullStatus = inst(0, null);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(nullStatus));
        assertThat(service.linkButton(INST_ID, "s", "b", OPERATOR)).containsEntry("canOperate", false);
    }

    // ==================== 意见评分 ====================

    @Test
    @DisplayName("评分：空参数抛「评分参数不能为空」；opinionId/scoreUserId 各有两级回退")
    void 评分参数回退() {
        assertThatThrownBy(() -> service.addOpinionScore(null))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("评分参数不能为空");
        assertThatThrownBy(() -> service.addOpinionScore(Map.of()))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("评分参数不能为空");

        Map<String, Object> data = new HashMap<>();
        data.put("id", "op-1");
        data.put("score", 4);
        data.put("userId", "u-1");
        when(opinionMapper.updateScore("op-1", 4, "u-1")).thenReturn(1);
        service.addOpinionScore(data);
        verify(opinionMapper).updateScore("op-1", 4, "u-1");

        Map<String, Object> direct = new HashMap<>();
        direct.put("opinionId", "op-2");
        direct.put("score", "5");
        direct.put("scoreUserId", "u-2");
        when(opinionMapper.updateScore("op-2", 5, "u-2")).thenReturn(1);
        service.addOpinionScore(direct);
        verify(opinionMapper).updateScore("op-2", 5, "u-2");
    }

    @Test
    @DisplayName("评分：ID 缺失抛「意见ID不能为空」；越界/null 抛「评分范围必须在0-5之间」；非数字优先抛「数值参数格式错误」")
    void 评分异常文案() {
        assertThatThrownBy(() -> service.addOpinionScore(Map.of("score", 3)))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("意见ID不能为空");

        assertThatThrownBy(() -> service.addOpinionScore(Map.of("opinionId", "op-1", "score", 6)))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("评分范围必须在0-5之间");
        assertThatThrownBy(() -> service.addOpinionScore(Map.of("opinionId", "op-1", "score", -1)))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("评分范围必须在0-5之间");
        assertThatThrownBy(() -> service.addOpinionScore(Map.of("opinionId", "op-1")))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("评分范围必须在0-5之间");

        // 校验顺序锁定：score 先解析，非数字异常早于「意见ID不能为空」
        assertThatThrownBy(() -> service.addOpinionScore(Map.of("score", "abc")))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("数值参数格式错误");
        verify(opinionMapper, never()).updateScore(anyString(), any(), anyString());
    }

    @Test
    @DisplayName("评分：更新行数 0 抛「意见不存在或评分更新失败」")
    void 评分零行抛错() {
        when(opinionMapper.updateScore("op-1", 3, "u-1")).thenReturn(0);
        Map<String, Object> data = new HashMap<>();
        data.put("opinionId", "op-1");
        data.put("score", 3);
        data.put("scoreUserId", "u-1");

        assertThatThrownBy(() -> service.addOpinionScore(data))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("意见不存在或评分更新失败");
    }

    // ==================== 相关数据 ====================

    @Test
    @DisplayName("相关数据保存：空参文案、stepId/loginName 回落、载荷 JSON 原样入库、零行抛错")
    void 相关数据保存() {
        assertThatThrownBy(() -> service.saveInstRelatedData(" ", Map.of("a", 1)))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("instId不能为空");
        assertThatThrownBy(() -> service.saveInstRelatedData(INST_ID, null))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("relatedData不能为空");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", "u-9");
        payload.put("userName", "张三");
        payload.put("moduleName", "合同");
        payload.put("dateId", "d-1");
        when(instRelatedDataRepository.save(any(InstRelatedData.class))).thenReturn(1);

        service.saveInstRelatedData(INST_ID, payload);

        ArgumentCaptor<InstRelatedData> saved = ArgumentCaptor.forClass(InstRelatedData.class);
        verify(instRelatedDataRepository).save(saved.capture());
        InstRelatedData po = saved.getValue();
        assertThat(po.getId()).hasSize(32).doesNotContain("-");
        assertThat(po.getInstId()).isEqualTo(INST_ID);
        // 无 stepId → default；无 loginName → 回落 userId；无 sortNo → 0
        assertThat(po.getStepId()).isEqualTo("default");
        assertThat(po.getLoginName()).isEqualTo("u-9");
        assertThat(po.getUserName()).isEqualTo("张三");
        assertThat(po.getModuleName()).isEqualTo("合同");
        assertThat(po.getDateId()).isEqualTo("d-1");
        assertThat(po.getSortNo()).isZero();
        assertThat(po.getCreateTime()).isNotNull();
        assertThat(po.getDataContent()).isEqualTo(com.alibaba.fastjson2.JSON.toJSONString(payload));

        when(instRelatedDataRepository.save(any(InstRelatedData.class))).thenReturn(0);
        assertThatThrownBy(() -> service.saveInstRelatedData(INST_ID, payload))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("保存相关数据失败");
    }

    @Test
    @DisplayName("相关数据列表与详情：空 instId 短路空列表；固定按 default 步骤查询；latest 取首条")
    void 相关数据查询() {
        assertThat(service.getInstRelatedDataList(" ")).isEqualTo(new ArrayList<>());
        verifyNoInteractions(instRelatedDataRepository);

        InstRelatedData row = InstRelatedData.builder()
                .id("row-1")
                .instId(INST_ID)
                .stepId("default")
                .dateId("d-1")
                .loginName("u-9")
                .userName("张三")
                .moduleName("合同")
                .sortNo(2)
                .dataContent("{}")
                .createTime(LocalDateTime.of(2026, 12, 6, 8, 0, 0))
                .build();
        when(instRelatedDataRepository.findByInstIdAndStepId(INST_ID, "default")).thenReturn(List.of(row));

        List<Map<String, Object>> list = service.getInstRelatedDataList(INST_ID);
        assertThat(list).hasSize(1);
        assertThat(list.get(0))
                .containsEntry("id", "row-1")
                .containsEntry("instId", INST_ID)
                .containsEntry("stepId", "default")
                .containsEntry("dateId", "d-1")
                .containsEntry("loginName", "u-9")
                .containsEntry("userName", "张三")
                .containsEntry("moduleName", "合同")
                .containsEntry("sortNo", 2)
                .containsEntry("dataContent", "{}")
                .containsEntry("createTime", LocalDateTime.of(2026, 12, 6, 8, 0, 0));

        Map<String, Object> detail = service.getInstRelatedData(INST_ID);
        assertThat(detail).containsKeys("instId", "list", "latest");
        assertThat(detail.get("latest")).isEqualTo(list.get(0));

        when(instRelatedDataRepository.findByInstIdAndStepId("other", "default")).thenReturn(List.of());
        assertThat(service.getInstRelatedData("other")).containsEntry("latest", null);
    }

    @Test
    @DisplayName("相关数据删除：空 id 抛「id不能为空」；零行抛「相关数据不存在或已删除」")
    void 相关数据删除() {
        assertThatThrownBy(() -> service.deleteInstRelatedDataById(" "))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("id不能为空");
        verifyNoInteractions(instRelatedDataRepository);

        when(instRelatedDataRepository.deleteById("row-1")).thenReturn(0);
        assertThatThrownBy(() -> service.deleteInstRelatedDataById("row-1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("相关数据不存在或已删除");

        when(instRelatedDataRepository.deleteById("row-2")).thenReturn(1);
        service.deleteInstRelatedDataById("row-2");
        verify(instRelatedDataRepository).deleteById("row-2");
    }

    // ==================== 定时提交 ====================

    @Test
    @DisplayName("定时提交删除：空 taskId 抛「taskId不能为空」；记录缺失抛「定时提交记录不存在」")
    void 定时提交校验() {
        assertThatThrownBy(() -> service.deleteInstTimingSubmit(" "))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("taskId不能为空");
        verifyNoInteractions(instTimingSubmitRepository);

        when(instTimingSubmitRepository.findByTaskId(TASK_ID)).thenReturn(null);
        assertThatThrownBy(() -> service.deleteInstTimingSubmit(TASK_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("定时提交记录不存在");
        verify(instTimingSubmitRepository, never()).deleteByInstId(anyString());
    }

    @Test
    @DisplayName("定时提交删除：按实例先删后撤，两行数任一为正即返回 true，全零返回 false")
    void 定时提交行数分支() {
        InstTimingSubmit timing = new InstTimingSubmit();
        timing.setInstId(INST_ID);
        when(instTimingSubmitRepository.findByTaskId(TASK_ID)).thenReturn(timing);

        when(instTimingSubmitRepository.deleteByInstId(INST_ID)).thenReturn(0);
        when(instTimingSubmitRepository.cancelByInstId(INST_ID)).thenReturn(1);
        assertThat(service.deleteInstTimingSubmit(TASK_ID)).isTrue();

        when(instTimingSubmitRepository.deleteByInstId(INST_ID)).thenReturn(2);
        when(instTimingSubmitRepository.cancelByInstId(INST_ID)).thenReturn(0);
        assertThat(service.deleteInstTimingSubmit(TASK_ID)).isTrue();

        when(instTimingSubmitRepository.deleteByInstId(INST_ID)).thenReturn(0);
        when(instTimingSubmitRepository.cancelByInstId(INST_ID)).thenReturn(0);
        assertThat(service.deleteInstTimingSubmit(TASK_ID)).isFalse();
    }
}
