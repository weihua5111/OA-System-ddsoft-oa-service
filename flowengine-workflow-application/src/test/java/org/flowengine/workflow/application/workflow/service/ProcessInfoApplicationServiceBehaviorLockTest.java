package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ProcessInstanceStatisticsDTO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstInfoQueryCriteria;
import org.flowengine.workflow.domain.model.opinion.ProcOpinion;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.InstUrgeRepository;
import org.flowengine.workflow.domain.repository.ProcOpinionRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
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
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessInfoApplicationService} 行为锁定测试（AD-002 第六批端口化先行）。
 *
 * <p>端口化前锁住现状：统计三路条件（starter/deleteStatus/status 等值与 ne）、
 * 首页月度四计数口径、getTitle 三级兜底、相关流程查询口径、
 * 紧急程度/工作名称异常文案与抛出顺序、urge 落库字段、handler 去重与姓名回退、
 * 意见时间线 resultText 映射、markStepRead 首读触发。端口化只允许替换注入类型，断言不得改动。
 *
 * <p>端口化后 Wrapper 条件断言改为 criteria 字段 / 端口入参断言（同一查询意图的新边界），
 * SQL 形状本身由适配器契约测试钉死。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessInfoApplicationService 行为锁定")
@Tag("dev")
class ProcessInfoApplicationServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0, 0);

    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private ProcOpinionRepository procOpinionRepository;
    @Mock
    private InstCcRepository instCcRepository;
    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private InstUrgeRepository instUrgeRepository;
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private TimingSubmitApplicationService timingSubmitApplicationService;
    @Mock
    private InstRelatedDataService instRelatedDataService;
    @Mock
    private SubmitPostProcessService submitPostProcessService;

    @InjectMocks
    private ProcessInfoApplicationService service;

    private static InstInfo instPo() {
        InstInfo po = new InstInfo();
        po.setInstId(INST_ID);
        po.setProcId("pid-001");
        po.setProcessName("请假流程");
        po.setName("请假申请");
        po.setSn("SN-001");
        po.setStarter("1001");
        po.setStatus(1);
        po.setDeleteStatus(0);
        po.setUrgency("general");
        po.setStartime(T1);
        po.setCurrentStepName("部门审批");
        po.setTaskid("task-001");
        return po;
    }

    private static ProcOpinion opinion(String stepId, String approver, String result) {
        ProcOpinion op = new ProcOpinion();
        op.setInstId(INST_ID);
        op.setStepId(stepId);
        op.setStepName("步骤" + stepId);
        op.setApprover(approver);
        op.setResult(result);
        op.setOpinion("意见" + approver);
        op.setCreateTime(T1);
        return op;
    }

    @Test
    @DisplayName("countDoAndDealInstNum：空白用户全 0 且不触库")
    void 统计空白用户全零() {
        ProcessInstanceStatisticsDTO dto = service.countDoAndDealInstNum(" ");

        assertThat(dto.getTodoCount()).isZero();
        assertThat(dto.getDoneCount()).isZero();
        assertThat(dto.getMyStartCount()).isZero();
        assertThat(dto.getTotalCount()).isZero();
        verify(instInfoRepository, never()).countByCriteria(any());
    }

    @Test
    @DisplayName("countDoAndDealInstNum：三路计数条件锁定（我的申请/运行中 status=1/已办 status≠1）")
    void 统计三路计数条件锁定() {
        when(instInfoRepository.countByCriteria(any())).thenReturn(6L, 4L, 2L);

        ProcessInstanceStatisticsDTO dto = service.countDoAndDealInstNum("1001");

        assertThat(dto.getMyStartCount()).isEqualTo(6L);
        assertThat(dto.getTodoCount()).isEqualTo(4L);
        assertThat(dto.getRunningCount()).isEqualTo(4L);
        assertThat(dto.getDoneCount()).isEqualTo(2L);
        assertThat(dto.getCompletedCount()).isEqualTo(2L);
        assertThat(dto.getTotalCount()).isEqualTo(6L);

        ArgumentCaptor<InstInfoQueryCriteria> captor = ArgumentCaptor.forClass(InstInfoQueryCriteria.class);
        verify(instInfoRepository, times(3)).countByCriteria(captor.capture());
        List<InstInfoQueryCriteria> criteriaList = captor.getAllValues();
        for (InstInfoQueryCriteria c : criteriaList) {
            assertThat(c.getStarter()).isEqualTo("1001");
            assertThat(c.getDeleteStatus()).isEqualTo(0);
        }
        assertThat(criteriaList.get(0).getStatus()).isNull();
        assertThat(criteriaList.get(0).getStatusNe()).isNull();
        assertThat(criteriaList.get(1).getStatus()).isEqualTo(1);
        assertThat(criteriaList.get(2).getStatusNe()).isEqualTo(1);
    }

    @Test
    @DisplayName("countDoAndDealInstNumOverall：全局待办 status=1 + 全部 deleteStatus=0")
    void 全局统计两路() {
        when(instInfoRepository.countByCriteria(any())).thenReturn(9L, 20L);

        ProcessInstanceStatisticsDTO dto = service.countDoAndDealInstNumOverall();

        assertThat(dto.getTodoCount()).isEqualTo(9L);
        assertThat(dto.getTotalCount()).isEqualTo(20L);
    }

    @Test
    @DisplayName("getFlowableInfo：指定月份四计数与月份键逐字（nowMoth/nowMothJB/nowMothYD/nowMothTH）")
    void 首页月度四计数口径() {
        when(instInfoRepository.countByCriteria(any())).thenReturn(7L, 4L);
        when(instCcRepository.countByModelIdAndCcTimeRange(eq("model-1"), any(), any())).thenReturn(5L);
        when(procOpinionRepository.countByResultAndCreateTimeRange(eq("back"), any(), any())).thenReturn(2L);

        Map<String, Object> info = service.getFlowableInfo("model-1", "{\"month\":\"2026-11\"}");

        assertThat(info.get("nowMoth")).isEqualTo(7L);
        assertThat(info.get("nowMothJB")).isEqualTo(4L);
        assertThat(info.get("nowMothYD")).isEqualTo(5L);
        assertThat(info.get("nowMothTH")).isEqualTo(2L);
        assertThat(info.get("month")).isEqualTo("2026-11");
        assertThat(info.get("monthStart")).isEqualTo("2026-11-01T00:00");
        assertThat(info.get("monthEnd")).isEqualTo("2026-12-01T00:00");
        verify(instCcRepository).countByModelIdAndCcTimeRange(
                "model-1", LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0));
        verify(procOpinionRepository).countByResultAndCreateTimeRange(
                "back", LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0));

        ArgumentCaptor<InstInfoQueryCriteria> captor = ArgumentCaptor.forClass(InstInfoQueryCriteria.class);
        verify(instInfoRepository, times(2)).countByCriteria(captor.capture());
        InstInfoQueryCriteria month = captor.getAllValues().get(0);
        assertThat(month.getDeleteStatus()).isEqualTo(0);
        assertThat(month.getStartimeGe()).isEqualTo(LocalDateTime.of(2026, 11, 1, 0, 0));
        assertThat(month.getStartimeLt()).isEqualTo(LocalDateTime.of(2026, 12, 1, 0, 0));
        assertThat(captor.getAllValues().get(1).getStatusNe()).isEqualTo(1);
    }

    @Test
    @DisplayName("getTitle：实例名优先 → 最新意见 stepName（LIMIT 1 倒序）→ procId → 空串")
    void 标题三级兜底() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));
        assertThat(service.getTitle("s1", "pid-001", INST_ID)).isEqualTo("请假申请");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        ProcOpinion op = opinion("s1", "u1", "approve");
        op.setStepName("部门审批");
        when(procOpinionRepository.findLatestByInstIdAndStepId(any(), any())).thenReturn(op);
        assertThat(service.getTitle("s1", "pid-001", INST_ID)).isEqualTo("部门审批");

        verify(procOpinionRepository).findLatestByInstIdAndStepId(INST_ID, "s1");

        when(procOpinionRepository.findLatestByInstIdAndStepId(any(), any())).thenReturn(null);
        assertThat(service.getTitle(null, "pid-001", null)).isEqualTo("pid-001");
        assertThat(service.getTitle(null, null, null)).isEmpty();
    }

    @Test
    @DisplayName("getRelatedInstList：同发起人同流程排除自身，startime 倒序 LIMIT 20")
    void 相关流程条件锁定() {
        assertThat(service.getRelatedInstList(" ")).isEmpty();

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        assertThat(service.getRelatedInstList(INST_ID)).isEmpty();

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));
        when(instInfoRepository.findRelatedInstList("1001", "pid-001", INST_ID))
                .thenReturn(List.of(instPo()));

        List<InstInfo> related = service.getRelatedInstList(INST_ID);

        assertThat(related).hasSize(1);
        verify(instInfoRepository).findRelatedInstList("1001", "pid-001", INST_ID);
    }

    @Test
    @DisplayName("countOneselfPercentage：百分比两位小数；空白用户 self=0 不下发第二条 SQL")
    void 个人百分比口径() {
        when(instInfoRepository.countByCriteria(any())).thenReturn(3L, 1L);

        Map<String, Object> r = service.countOneselfPercentage("1001");

        assertThat(r.get("total")).isEqualTo(3L);
        assertThat(r.get("self")).isEqualTo(1L);
        assertThat(r.get("percentage")).isEqualTo(33.33);

        when(instInfoRepository.countByCriteria(any())).thenReturn(3L);
        Map<String, Object> blank = service.countOneselfPercentage(null);
        assertThat(blank.get("self")).isEqualTo(0L);
        assertThat(blank.get("percentage")).isEqualTo(0.0);
    }

    @Test
    @DisplayName("updateUrgency：异常文案与抛出顺序逐字；空值归一 general、入参 trim")
    void 更新紧急程度文案与归一() {
        assertThatThrownBy(() -> service.updateUrgency(" ", "urgent"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程实例ID不能为空");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.updateUrgency(INST_ID, "urgent"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程实例不存在");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));
        when(instInfoRepository.updateUrgency(INST_ID, "general")).thenReturn(0);
        assertThatThrownBy(() -> service.updateUrgency(INST_ID, " "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("更新紧急程度失败");

        when(instInfoRepository.updateUrgency(INST_ID, "urgent")).thenReturn(1);
        service.updateUrgency(INST_ID, " urgent ");
        verify(instInfoRepository).updateUrgency(INST_ID, "urgent");
    }

    @Test
    @DisplayName("updateWorkName：异常文案与抛出顺序逐字；trim 后落库")
    void 更新工作名称文案() {
        assertThatThrownBy(() -> service.updateWorkName(" ", "w"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程实例ID不能为空");
        assertThatThrownBy(() -> service.updateWorkName(INST_ID, " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("工作名称不能为空");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.updateWorkName(INST_ID, "w"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程实例不存在");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));
        when(instInfoRepository.updateWorkName(INST_ID, "w")).thenReturn(0);
        assertThatThrownBy(() -> service.updateWorkName(INST_ID, "w"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("更新工作名称失败");

        when(instInfoRepository.updateWorkName(INST_ID, "w2")).thenReturn(1);
        service.updateWorkName(INST_ID, " w2 ");
        verify(instInfoRepository).updateWorkName(INST_ID, "w2");
    }

    @Test
    @DisplayName("getProcessInstProfile：字段映射锁定；不存在返回 success=false 文案「流程实例不存在」")
    void 流程状况字段映射() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));

        Map<String, Object> profile = service.getProcessInstProfile(INST_ID);

        assertThat(profile.get("instId")).isEqualTo(INST_ID);
        assertThat(profile.get("procId")).isEqualTo("pid-001");
        assertThat(profile.get("procName")).isEqualTo("请假流程");
        assertThat(profile.get("stepId")).isNull();
        assertThat(profile.get("stepName")).isEqualTo("部门审批");
        assertThat(profile.get("taskId")).isEqualTo("task-001");
        assertThat(profile.get("status")).isEqualTo(1);
        assertThat(profile.get("urgency")).isEqualTo("general");
        assertThat(profile.get("startTime")).isEqualTo(T1);
        assertThat(profile.get("starter")).isEqualTo("1001");
        assertThat(profile.get("title")).isEqualTo("请假申请");
        assertThat(profile.get("success")).isEqualTo(true);

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        Map<String, Object> missing = service.getProcessInstProfile(INST_ID);
        assertThat(missing.get("success")).isEqualTo(false);
        assertThat(missing.get("message")).isEqualTo("流程实例不存在");
    }

    @Test
    @DisplayName("getInstColumnData：动态列未知列名 null 占位；实例不存在 totalCount=0")
    void 表单列数据动态列() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));

        Map<String, Object> r = service.getInstColumnData(INST_ID, "instId,name,unknown", 1, 20);

        assertThat(r.get("totalCount")).isEqualTo(1);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> data = (List<Map<String, Object>>) r.get("data");
        assertThat(data.get(0).get("instId")).isEqualTo(INST_ID);
        assertThat(data.get(0).get("name")).isEqualTo("请假申请");
        assertThat(data.get(0)).containsEntry("unknown", null);

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        Map<String, Object> missing = service.getInstColumnData(INST_ID, "instId", 0, 0);
        assertThat(missing.get("totalCount")).isEqualTo(0);
        assertThat(missing.get("pageNo")).isEqualTo(1);
        assertThat(missing.get("pageSize")).isEqualTo(20);
    }

    @Test
    @DisplayName("countDelNum：deleteStatus=1 恒定 + 可选 starter/procId；异常吞掉返回 0")
    void 删除数量条件与异常兜底() {
        when(instInfoRepository.countByCriteria(any())).thenReturn(5L);

        assertThat(service.countDelNum("1001", "pid-001", null, null)).isEqualTo(5L);

        ArgumentCaptor<InstInfoQueryCriteria> captor = ArgumentCaptor.forClass(InstInfoQueryCriteria.class);
        verify(instInfoRepository).countByCriteria(captor.capture());
        assertThat(captor.getValue().getDeleteStatus()).isEqualTo(1);
        assertThat(captor.getValue().getStarter()).isEqualTo("1001");
        assertThat(captor.getValue().getProcId()).isEqualTo("pid-001");

        when(instInfoRepository.countByCriteria(any())).thenThrow(new RuntimeException("db"));
        assertThat(service.countDelNum("1001", null, null, null)).isZero();
    }

    @Test
    @DisplayName("getFlowbelPJ：无实例兜底文案「未查询到拼接上下文」，外层 message 恒 OK")
    void 拼接数据兜底文案() {
        Map<String, Object> r = service.getFlowbelPJ("pid", "s1", null);

        assertThat(r.get("success")).isEqualTo(true);
        assertThat(r.get("message")).isEqualTo("OK");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> data = (List<Map<String, Object>>) r.get("data");
        assertThat(data.get(0).get("message")).isEqualTo("未查询到拼接上下文");
    }

    @Test
    @DisplayName("getInstInfo：success 标志与字段映射；getLinkButton 按 deleteStatus/status 出按钮")
    void 实例信息与链接按钮() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));

        Map<String, Object> info = service.getInstInfo(INST_ID);
        assertThat(info.get("success")).isEqualTo(true);
        assertThat(info.get("sn")).isEqualTo("SN-001");
        assertThat(info.get("startTime")).isEqualTo(T1);

        Map<String, Object> buttons = service.getLinkButton(INST_ID, "s1");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> btns = (List<Map<String, Object>>) buttons.get("buttons");
        assertThat(btns).hasSize(2);
        assertThat(btns.get(0).get("key")).isEqualTo("detail");
        assertThat(btns.get(1).get("key")).isEqualTo("urge");

        InstInfo ended = instPo();
        ended.setStatus(2);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(ended));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> onlyDetail =
                (List<Map<String, Object>>) service.getLinkButton(INST_ID, "s1").get("buttons");
        assertThat(onlyDetail).hasSize(1);

        InstInfo deleted = instPo();
        deleted.setDeleteStatus(1);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(deleted));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> none =
                (List<Map<String, Object>>) service.getLinkButton(INST_ID, "s1").get("buttons");
        assertThat(none).isEmpty();
    }

    @Test
    @DisplayName("getFormSetting：stepFormInfo 有值透传 raw，空则结构化空配置「{}」")
    void 表单设置raw兜底() {
        InstInfo po = instPo();
        po.setStepFormInfo("{\"a\":1}");
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(po));

        @SuppressWarnings("unchecked")
        Map<String, Object> config = (Map<String, Object>) service.getFormSetting("pid", "s1", INST_ID).get("formConfig");
        assertThat(config.get("raw")).isEqualTo("{\"a\":1}");
        assertThat(config.get("readOnly")).isEqualTo(false);
        assertThat(config.get("attachmentsEnabled")).isEqualTo(true);

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));
        @SuppressWarnings("unchecked")
        Map<String, Object> empty = (Map<String, Object>) service.getFormSetting("pid", "s1", INST_ID).get("formConfig");
        assertThat(empty.get("raw")).isEqualTo("{}");
    }

    @Test
    @DisplayName("getProcessHandler：createTime 倒序、userId/approver 与 userName/approverName 回退、去重保序")
    void 流程处理器去重与回退() {
        ProcOpinion op1 = opinion("s1", "u1", "approve");
        op1.setUserName("张三");
        ProcOpinion op2 = opinion("s1", "u1", "reject");
        ProcOpinion op3 = opinion("s2", "u2", "approve");
        op3.setApproverName("李四");
        when(procOpinionRepository.listByInstIdOrderByCreateTimeDesc(INST_ID))
                .thenReturn(List.of(op1, op2, op3));

        Map<String, Object> r = service.getProcessHandler("pid", INST_ID);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> handlers = (List<Map<String, Object>>) r.get("handlers");
        assertThat(handlers).hasSize(2);
        assertThat(handlers.get(0).get("userId")).isEqualTo("u1");
        assertThat(handlers.get(0).get("userName")).isEqualTo("张三");
        assertThat(handlers.get(1).get("userId")).isEqualTo("u2");
        assertThat(handlers.get(1).get("userName")).isEqualTo("李四");

        verify(procOpinionRepository).listByInstIdOrderByCreateTimeDesc(INST_ID);
    }

    @Test
    @DisplayName("getStepHandler：instId+stepId 双条件；任一空白返回空 handlers")
    void 步骤处理器双条件() {
        assertThat((List<?>) service.getStepHandler("pid", " ", INST_ID).get("handlers")).isEmpty();

        when(procOpinionRepository.listByInstIdAndStepIdOrderByCreateTimeDesc(INST_ID, "s1"))
                .thenReturn(List.of(opinion("s1", "u1", "approve")));
        Map<String, Object> r = service.getStepHandler("pid", "s1", INST_ID);
        assertThat((List<?>) r.get("handlers")).hasSize(1);

        verify(procOpinionRepository).listByInstIdAndStepIdOrderByCreateTimeDesc(INST_ID, "s1");
    }

    @Test
    @DisplayName("urgeProcess：异常文案逐字；落库字段锁定（type=host/result=urge/opinion=催办提醒）")
    void 催办落库字段锁定() {
        assertThatThrownBy(() -> service.urgeProcess("u1", " ", "s1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程实例ID不能为空");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.urgeProcess("u1", INST_ID, "s1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程实例不存在");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));
        service.urgeProcess("u1", INST_ID, "s1");

        ArgumentCaptor<ProcOpinion> captor = ArgumentCaptor.forClass(ProcOpinion.class);
        verify(procOpinionRepository).insert(captor.capture());
        ProcOpinion op = captor.getValue();
        assertThat(op.getInstId()).isEqualTo(INST_ID);
        assertThat(op.getStepId()).isEqualTo("s1");
        assertThat(op.getStepName()).isEqualTo("部门审批");
        assertThat(op.getUserId()).isEqualTo("u1");
        assertThat(op.getUserName()).isEqualTo("u1");
        assertThat(op.getType()).isEqualTo("host");
        assertThat(op.getResult()).isEqualTo("urge");
        assertThat(op.getOpinion()).isEqualTo("催办提醒");
        assertThat(op.getCreateTime()).isNotNull();
    }

    @Test
    @DisplayName("urgeSingleUser：被催办人空文案逐字；两条意见落库，第二条 urge_single 目标 trim")
    void 单用户催办两条落库() {
        assertThatThrownBy(() -> service.urgeSingleUser("u1", INST_ID, "s1", " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("被催办人不能为空");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));
        service.urgeSingleUser("u1", INST_ID, "s1", " zhangsan ");

        ArgumentCaptor<ProcOpinion> captor = ArgumentCaptor.forClass(ProcOpinion.class);
        verify(procOpinionRepository, times(2)).insert(captor.capture());
        ProcOpinion second = captor.getAllValues().get(1);
        assertThat(second.getResult()).isEqualTo("urge_single");
        assertThat(second.getOpinion()).isEqualTo("催办目标:zhangsan");
        assertThat(second.getStepName()).isNull();
    }

    @Test
    @DisplayName("countInstStepDealNum：按 stepId 分组计数，空 stepId 不计入分组但计入 total")
    void 步骤办理数分组计数() {
        Map<String, Object> blank = service.countInstStepDealNum(" ");
        assertThat(blank.get("total")).isEqualTo(0);

        ProcOpinion noStep = opinion(null, "u3", "approve");
        when(procOpinionRepository.listByInstId(INST_ID))
                .thenReturn(List.of(opinion("s1", "u1", "approve"), opinion("s1", "u2", "approve"),
                        opinion("s2", "u1", "approve"), noStep));

        Map<String, Object> r = service.countInstStepDealNum(INST_ID);

        assertThat(r.get("total")).isEqualTo(4);
        @SuppressWarnings("unchecked")
        Map<String, Long> counts = (Map<String, Long>) r.get("stepDealCounts");
        assertThat(counts).containsEntry("s1", 2L).containsEntry("s2", 1L).hasSize(2);
    }

    @Test
    @DisplayName("isSubscribed：count>0 才 true；空白入参 false 不触库")
    void 订阅判定() {
        assertThat(service.isSubscribed(" ", INST_ID)).isFalse();
        assertThat(service.isSubscribed("u1", " ")).isFalse();

        when(instCcRepository.countByInstIdAndUserId(INST_ID, "u1")).thenReturn(1);
        assertThat(service.isSubscribed("u1", INST_ID)).isTrue();

        when(instCcRepository.countByInstIdAndUserId(INST_ID, "u1")).thenReturn(0);
        assertThat(service.isSubscribed("u1", INST_ID)).isFalse();
    }

    @Test
    @DisplayName("getListNum：recent/query 真实计数，favorite 从缓存读（字符串数字兼容）")
    void 发起数量统计三键() {
        when(instInfoRepository.countByCriteria(any())).thenReturn(3L, 8L);
        @SuppressWarnings("unchecked")
        ValueOperations<String, Object> ops = org.mockito.Mockito.mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(ops);
        when(ops.get("flowengine:favorite:count:1001")).thenReturn("12");

        Map<String, Object> r = service.getListNum("1001");

        assertThat(r.get("recent")).isEqualTo(3L);
        assertThat(r.get("query")).isEqualTo(8L);
        assertThat(r.get("favorite")).isEqualTo(12L);
    }

    @Test
    @DisplayName("getListTypeNum：三状态计数与 total 求和")
    void 分类数量统计() {
        when(instInfoRepository.countByCriteria(any())).thenReturn(1L, 2L, 3L);

        Map<String, Object> r = service.getListTypeNum("1001");

        assertThat(r.get("running")).isEqualTo(1L);
        assertThat(r.get("completed")).isEqualTo(2L);
        assertThat(r.get("suspended")).isEqualTo(3L);
        assertThat(r.get("total")).isEqualTo(6L);

        ArgumentCaptor<InstInfoQueryCriteria> captor = ArgumentCaptor.forClass(InstInfoQueryCriteria.class);
        verify(instInfoRepository, times(3)).countByCriteria(captor.capture());
        assertThat(captor.getAllValues().get(0).getStatus()).isEqualTo(1);
        assertThat(captor.getAllValues().get(0).getDeleteStatus()).isEqualTo(0);
        assertThat(captor.getAllValues().get(1).getStatus()).isEqualTo(2);
        assertThat(captor.getAllValues().get(1).getDeleteStatus()).isEqualTo(0);
        assertThat(captor.getAllValues().get(2).getStatus()).isEqualTo(3);
        assertThat(captor.getAllValues().get(2).getDeleteStatus()).isEqualTo(0);
    }

    @Test
    @DisplayName("getProcessTimeline：resultText 映射逐字；异常返回空列表不抛")
    void 时间线结果文案映射() {
        ProcOpinion approve = opinion("s1", "u1", "approve");
        ProcOpinion back = opinion("s1", "u1", "back");
        ProcOpinion nullResult = opinion("s1", "u1", null);
        ProcOpinion unknown = opinion("s1", "u1", "xxx");
        when(procOpinionRepository.listByInstIdAndStepIdOrderByCreateTimeAsc(eq(INST_ID), isNull()))
                .thenReturn(List.of(approve, back, nullResult, unknown));

        List<Map<String, Object>> timeline = service.getProcessTimeline(INST_ID);

        assertThat(timeline.get(0).get("resultText")).isEqualTo("通过");
        assertThat(timeline.get(1).get("resultText")).isEqualTo("退回");
        assertThat(timeline.get(2).get("resultText")).isEqualTo("待处理");
        assertThat(timeline.get(3).get("resultText")).isEqualTo("未知");
        assertThat(timeline.get(0).get("stepName")).isEqualTo("步骤s1");

        when(procOpinionRepository.listByInstIdAndStepIdOrderByCreateTimeAsc(eq(INST_ID), isNull()))
                .thenThrow(new RuntimeException("db"));
        assertThat(service.getProcessTimeline(INST_ID)).isEmpty();
    }

    @Test
    @DisplayName("markStepRead：首读才触发 stepRead 附加操作；空白入参 false")
    void 首读触发附加操作() {
        assertThat(service.markStepRead(" ", "s1", "u1")).isFalse();

        when(stepSignUserRepository.markRead(INST_ID, "s1", "u1")).thenReturn(1);
        assertThat(service.markStepRead(INST_ID, "s1", "u1")).isTrue();
        verify(submitPostProcessService).triggerAppendFun(
                INST_ID, "s1", SubmitPostProcessService.APPEND_FUN_STEP_READ, null, "u1");

        when(stepSignUserRepository.markRead(INST_ID, "s1", "u1")).thenReturn(0);
        assertThat(service.markStepRead(INST_ID, "s1", "u1")).isFalse();
        verify(submitPostProcessService, times(1)).triggerAppendFun(
                anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    @DisplayName("getInstStepDealResult：按 stepId 分组（null→unknown），意见条目字段锁定")
    void 步骤处理结果分组() {
        ProcOpinion op = opinion("s1", "u1", "approve");
        op.setUserName("张三");
        ProcOpinion noStep = opinion(null, "u2", "approve");
        when(procOpinionRepository.listByInstIdAndStepIdOrderByCreateTimeAsc(eq(INST_ID), isNull()))
                .thenReturn(List.of(op, noStep));

        Map<String, Object> r = service.getInstStepDealResult(INST_ID);

        assertThat(r.get("success")).isEqualTo(true);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> stepResults = (List<Map<String, Object>>) r.get("stepResults");
        assertThat(stepResults).hasSize(2);
        Map<String, Object> s1 = stepResults.stream()
                .filter(m -> "s1".equals(m.get("stepId"))).findFirst().orElseThrow();
        assertThat(s1.get("stepName")).isEqualTo("步骤s1");
        assertThat(s1.get("count")).isEqualTo(1);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> opinions = (List<Map<String, Object>>) s1.get("opinions");
        assertThat(opinions.get(0).get("userName")).isEqualTo("张三");
        assertThat(opinions.get(0).get("createTime")).isEqualTo(T1);
    }

    @Test
    @DisplayName("getInstStepDealInfo：历史活动缺失走意见兜底时间线，办理人姓名/头像补全")
    void 意见兜底时间线与用户补全() {
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn(null);
        when(flowableEngineGateway.countHistoricProcessInstances(INST_ID)).thenReturn(0L);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(instPo()));
        when(flowableEngineGateway.listAllHistoricActivities(INST_ID)).thenReturn(List.of());
        ProcOpinion op = opinion("s1", "1", "approve");
        when(procOpinionRepository.listByInstIdAndStepIdOrderByCreateTimeAsc(eq(INST_ID), isNull()))
                .thenReturn(List.of(op));
        SysUser user = new SysUser();
        user.setUserId(1L);
        user.setNickName("张三");
        user.setUserName("zhangsan");
        user.setAvatar(5L);
        when(sysUserRepository.findByUserIds(anyList())).thenReturn(List.of(user));

        Map<String, Object> r = service.getInstStepDealInfo(INST_ID, null);

        assertThat(r.get("success")).isEqualTo(true);
        assertThat(r.get("procInstId")).isEqualTo(INST_ID);
        assertThat(r.get("total")).isEqualTo(1);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> data = (List<Map<String, Object>>) r.get("data");
        Map<String, Object> step = data.get(0);
        assertThat(step.get("stepId")).isEqualTo("s1");
        assertThat(step.get("stepType")).isEqualTo("userTask");
        assertThat(step.get("status")).isEqualTo(0);
        assertThat(step.get("auto")).isEqualTo(false);
        assertThat(step.get("children")).isInstanceOf(java.util.Collection.class);
        @SuppressWarnings("unchecked")
        java.util.Collection<Map<String, Object>> children =
                (java.util.Collection<Map<String, Object>>) step.get("children");
        Map<String, Object> child = children.iterator().next();
        assertThat(child.get("userId")).isEqualTo("1");
        assertThat(child.get("userName")).isEqualTo("张三");
        assertThat(child.get("loginName")).isEqualTo("zhangsan");
        assertThat(child.get("photo")).isEqualTo("5");
        assertThat(child.get("opinion")).isEqualTo("意见1");
        assertThat(child.get("result")).isEqualTo("approve");
        assertThat(child.get("urgeStatus")).isEqualTo(0);
        assertThat(child.get("urgeNum")).isEqualTo(0);
    }

    @Test
    @DisplayName("getInstTypeDealList：实例解析失败返回空壳 success=true；countStepDealNum 全 0")
    void 实例解析失败空壳() {
        when(flowableEngineGateway.findProcInstIdByBusinessKey(INST_ID)).thenReturn(null);
        when(flowableEngineGateway.countHistoricProcessInstances(INST_ID)).thenReturn(0L);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        Map<String, Object> r = service.getInstTypeDealList(INST_ID, 1, "s1");

        assertThat(r.get("success")).isEqualTo(true);
        assertThat(r.get("total")).isEqualTo(0);
        assertThat((List<?>) r.get("data")).isEmpty();
        assertThat((List<?>) r.get("hostList")).isEmpty();
        assertThat(r.get("hostCount")).isEqualTo(0);

        Map<String, Object> num = service.countStepDealNum(INST_ID, "1001");
        assertThat(num.get("success")).isEqualTo(true);
        assertThat(num.get("allNum")).isEqualTo(0);
        assertThat(num.get("advanceRead")).isEqualTo(0);
    }

    @Test
    @DisplayName("getCateList/getListTo：内存分页口径与 totalCount 全量；deleteStatus=0 恒定")
    void 分类与流程列表内存分页() {
        when(instInfoRepository.findByCriteria(any())).thenReturn(List.of(instPo(), instPo(), instPo()));

        Map<String, Object> cate = service.getCateList("1001", null, null, null, "请假", 0, 2, 2);

        assertThat(cate.get("totalCount")).isEqualTo(3);
        assertThat(cate.get("pageNo")).isEqualTo(2);
        assertThat((List<?>) cate.get("data")).hasSize(1);

        Map<String, Object> listTo = service.getListTo("pid-001,pid-002", null, 1, 20);
        assertThat(listTo.get("totalCount")).isEqualTo(3);
        assertThat((List<?>) listTo.get("data")).hasSize(3);

        ArgumentCaptor<InstInfoQueryCriteria> captor = ArgumentCaptor.forClass(InstInfoQueryCriteria.class);
        verify(instInfoRepository, times(2)).findByCriteria(captor.capture());
        InstInfoQueryCriteria cateCriteria = captor.getAllValues().get(0);
        assertThat(cateCriteria.getDeleteStatus()).isEqualTo(0);
        assertThat(cateCriteria.getName()).isEqualTo("请假");
        assertThat(cateCriteria.getStarter()).isEqualTo("1001");
        assertThat(cateCriteria.isOrderByStartimeDesc()).isTrue();
        InstInfoQueryCriteria listToCriteria = captor.getAllValues().get(1);
        assertThat(listToCriteria.getDeleteStatus()).isEqualTo(0);
        assertThat(listToCriteria.getProcIds()).containsExactly("pid-001", "pid-002");
        assertThat(listToCriteria.isOrderByStartimeDesc()).isTrue();
    }
}