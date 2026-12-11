package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.application.step.StepOperationConfigApplicationServiceImpl;
import org.flowengine.workflow.application.workflow.dto.HistoryStepDTO;
import org.flowengine.workflow.application.workflow.dto.PagedResult;
import org.flowengine.workflow.application.workflow.dto.TaskDetailDTO;
import org.flowengine.workflow.application.workflow.dto.TaskUserProfile;
import org.flowengine.workflow.application.workflow.dto.TaskVO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStepBrief;
import org.flowengine.workflow.domain.model.instance.InstStepDetail;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link TaskQueryService} 行为锁定测试（AD-002 第五批端口化先行）。
 *
 * <p>端口化前锁住现状：任务不存在/用户不存在异常文案逐字、
 * convertToVO 字段映射（createTime/readTime 走 toString）、
 * getTaskHistory 的 opinionTypeStr 映射与 HistoryStepDTO 组装、
 * enrichTasks 的 instName 兜底优先级（name → processName）、
 * userName/starterName 姓名回退（nickName 优先、空则 userName、再空回退 ID）、
 * isru = status != 3、常规按钮 JSON、diagnoseFlowData 的 issues 文案。
 * 端口化只允许替换注入类型，断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("TaskQueryService 行为锁定")
@Tag("dev")
class TaskQueryServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final String TASK_ID = "task-001";
    private static final LocalDateTime CREATE_TIME = LocalDateTime.of(2026, 12, 1, 10, 0, 0);
    private static final LocalDateTime READ_TIME = LocalDateTime.of(2026, 12, 1, 11, 0, 0);

    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();
    @Mock
    private OpinionRepository opinionRepository;
    @Mock
    private OpinionApplicationService opinionApplicationService;
    @Mock
    private ProcessOperateLogRepository processOperateLogRepository;
    @Mock
    private StepOperationConfigApplicationServiceImpl stepOperationConfigService;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private TaskSupportService taskSupportService;

    @InjectMocks
    private TaskQueryService service;

    private static StepSignUser signRow(String taskId, String instId, String userId) {
        StepSignUser po = new StepSignUser();
        po.setTaskId(taskId);
        po.setInstid(instId);
        po.setStepid("step-001");
        po.setUserId(userId);
        po.setUserType(1);
        po.setDealStatus(0);
        po.setCreateTime(CREATE_TIME);
        po.setReadTime(READ_TIME);
        po.setProcKey("pk-001");
        return po;
    }

    @Test
    @DisplayName("getTaskDetail：任务不存在文案「任务不存在: 」+taskId")
    void 任务详情不存在时文案逐字() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.getTaskDetail(TASK_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务不存在: " + TASK_ID);
    }

    @Test
    @DisplayName("getTaskDetail：VO 字段映射逐字（stepId←stepid、instId←instid、时间走 toString）")
    void 任务详情VO字段映射锁定() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(signRow(TASK_ID, INST_ID, "100"));

        TaskVO vo = service.getTaskDetail(TASK_ID);

        assertThat(vo.getTaskId()).isEqualTo(TASK_ID);
        assertThat(vo.getStepId()).isEqualTo("step-001");
        assertThat(vo.getInstId()).isEqualTo(INST_ID);
        assertThat(vo.getUserId()).isEqualTo("100");
        assertThat(vo.getUserType()).isEqualTo(1);
        assertThat(vo.getDealStatus()).isEqualTo(0);
        assertThat(vo.getCreateTime()).isEqualTo(CREATE_TIME.toString());
        assertThat(vo.getReceiveTime()).isEqualTo(READ_TIME.toString());
    }

    @Test
    @DisplayName("getTaskHistory：任务不存在文案与 getTaskDetail 一致")
    void 任务历史不存在时文案逐字() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.getTaskHistory(TASK_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务不存在: " + TASK_ID);
    }

    @Test
    @DisplayName("getTaskHistory：opinionType=4→reject、未知码→unknown、null→null；HistoryStepDTO 组装口径")
    void 任务历史意见映射锁定() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(signRow(TASK_ID, INST_ID, "100"));
        Opinion reject = new Opinion();
        reject.setStepId("step-001");
        reject.setUserId("200");
        reject.setOpinionType(4);
        reject.setContent("不同意");
        reject.setCreateTime(CREATE_TIME);
        Opinion unknown = new Opinion();
        unknown.setStepId("step-002");
        unknown.setOpinionType(99);
        Opinion nullType = new Opinion();
        nullType.setStepId("step-003");
        when(opinionRepository.findByInstId(INST_ID)).thenReturn(List.of(reject, unknown, nullType));
        when(taskSupportService.getUserNameById("200")).thenReturn("李四");

        List<HistoryStepDTO> history = service.getTaskHistory(TASK_ID);

        assertThat(history).hasSize(3);
        HistoryStepDTO first = history.get(0);
        assertThat(first.getStepId()).isEqualTo("step-001");
        assertThat(first.getStepKey()).isEqualTo("step-001");
        assertThat(first.getStepName()).isEqualTo("step-001");
        assertThat(first.getAssigneeId()).isEqualTo("200");
        assertThat(first.getAssigneeName()).isEqualTo("李四");
        assertThat(first.getStatus()).isEqualTo("completed");
        assertThat(first.getResult()).isEqualTo("reject");
        assertThat(first.getComment()).isEqualTo("不同意");
        assertThat(first.getStartTime()).isEqualTo(CREATE_TIME.toString());
        assertThat(first.getEndTime()).isEqualTo(CREATE_TIME.toString());
        assertThat(first.getDuration()).isNull();
        assertThat(history.get(1).getResult()).isEqualTo("unknown");
        assertThat(history.get(2).getResult()).isNull();
    }

    @Test
    @DisplayName("getUserInfo：用户不存在文案「用户不存在: 」+userId")
    void 用户信息不存在时文案逐字() {
        when(sysUserRepository.findByUserId(1L)).thenReturn(null);

        assertThatThrownBy(() -> service.getUserInfo(1L))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("用户不存在: 1");
    }

    @Test
    @DisplayName("getUserInfo：TaskUserProfile 四元组（deptName 恒 null）")
    void 用户信息映射锁定() {
        SysUser u = new SysUser();
        u.setUserId(1L);
        u.setUserName("admin");
        u.setNickName("管理员");
        when(sysUserRepository.findByUserId(1L)).thenReturn(u);

        TaskUserProfile profile = service.getUserInfo(1L);

        assertThat(profile.getUserId()).isEqualTo(1L);
        assertThat(profile.getLoginName()).isEqualTo("admin");
        assertThat(profile.getNickName()).isEqualTo("管理员");
        assertThat(profile.getDeptName()).isNull();
    }

    @Test
    @DisplayName("getMyTasks：userId 经 resolveCurrentUserId 兜底后查 selectByUserId；空列表返回空")
    void 待办查询走登录态兜底() {
        when(taskSupportService.resolveCurrentUserId(null)).thenReturn("9");
        when(stepSignUserRepository.listByUserId("9")).thenReturn(List.of());

        List<TaskVO> tasks = service.getMyTasks(null);

        assertThat(tasks).isEmpty();
        verify(stepSignUserRepository).listByUserId("9");
    }

    @Test
    @DisplayName("getMyTaskInstIds：去重保序，null/空白 instId 剔除")
    void 待办实例ID去重保序() {
        when(taskSupportService.resolveCurrentUserId("u")).thenReturn("u");
        StepSignUser r1 = signRow("t1", "i1", "100");
        StepSignUser r2 = signRow("t2", "i1", "100");
        StepSignUser r3 = signRow("t3", null, "100");
        StepSignUser r4 = signRow("t4", "  ", "100");
        StepSignUser r5 = signRow("t5", "i2", "100");
        when(stepSignUserRepository.listByUserId("u")).thenReturn(List.of(r1, r2, r3, r4, r5));

        assertThat(service.getMyTaskInstIds("u")).containsExactly("i1", "i2");
    }

    @Test
    @DisplayName("getTodoTasks：offset=(pageNum-1)*pageSize 且不小于 0；total 走 countTodoByUserId")
    void 待办分页偏移与计数口径() {
        when(stepSignUserRepository.listTodoByUserIdPage("1", 0, 10))
                .thenReturn(List.of(signRow(TASK_ID, INST_ID, "100")));
        when(stepSignUserRepository.countTodoByUserId("1")).thenReturn(42L);

        PagedResult<TaskVO> page = service.getTodoTasks(1L, 0, 10);

        assertThat(page.getTotal()).isEqualTo(42L);
        assertThat(page.getRecords()).hasSize(1);
        assertThat(page.getRecords().get(0).getTaskId()).isEqualTo(TASK_ID);
        verify(stepSignUserRepository).listTodoByUserIdPage("1", 0, 10);
    }

    @Test
    @DisplayName("getMyDoneTasksCount：走 resolveCurrentUserId + countDoneByUserId")
    void 已办计数走登录态兜底() {
        when(taskSupportService.resolveCurrentUserId(null)).thenReturn("9");
        when(stepSignUserRepository.countDoneByUserId("9")).thenReturn(7L);

        assertThat(service.getMyDoneTasksCount(null)).isEqualTo(7L);
    }

    private InstInfo instInfo(String name, String processName, Integer status) {
        InstInfo po = new InstInfo();
        po.setInstId(INST_ID);
        po.setName(name);
        po.setProcessName(processName);
        po.setCurrentStepName("步骤一");
        po.setCurrentStepId("step-001");
        po.setProcKey("pk-001");
        po.setProcId("proc-001");
        po.setSn("SN-001");
        po.setUrgency("1");
        po.setStartime(CREATE_TIME);
        po.setStatus(status);
        po.setHoldUpStatus(0);
        po.setTimeOutStatus(0);
        po.setDeleteStatus(0);
        po.setBusinessKey("bk-001");
        po.setBusinessType("bt-001");
        po.setTenantId(9L);
        po.setStarter("200");
        return po;
    }

    private void givenEnrichDeps(InstInfo inst) {
        when(instInfoRepository.findByInstIds(anyList())).thenReturn(List.of(inst));
        SysUser assignee = new SysUser();
        assignee.setUserId(100L);
        assignee.setNickName("张三");
        SysUser starter = new SysUser();
        starter.setUserId(200L);
        starter.setNickName("");
        starter.setUserName("lisi");
        when(sysUserRepository.findByUserIds(anyList())).thenReturn(List.of(assignee, starter));
        InstStepBrief step = new InstStepBrief();
        step.setInstId(INST_ID);
        step.setCurhandler("100,200");
        when(instStepQueryRepository.findCurrentStepsByInstIds(anyList())).thenReturn(List.of(step));
        when(stepOperationConfigService.getConfigsByDefinitionIds(anyList())).thenReturn(Map.of());
    }

    @Test
    @DisplayName("enrichTasks：name 空白时 instName 回退 processName；isru=status!=3；姓名回退链")
    void 列表富化兜底口径锁定() throws Exception {
        when(taskSupportService.resolveCurrentUserId("u")).thenReturn("u");
        when(stepSignUserRepository.listByUserId("u")).thenReturn(List.of(signRow(TASK_ID, INST_ID, "100")));
        givenEnrichDeps(instInfo("  ", "流程A", 1));

        List<TaskVO> tasks = service.getMyTasks("u");

        assertThat(tasks).hasSize(1);
        TaskVO vo = tasks.get(0);
        assertThat(vo.getInstName()).isEqualTo("流程A");
        assertThat(vo.getProcessName()).isEqualTo("流程A");
        assertThat(vo.getStepName()).isEqualTo("步骤一");
        assertThat(vo.getCurstep()).isEqualTo("步骤一");
        assertThat(vo.getProcKey()).isEqualTo("pk-001");
        assertThat(vo.getProcId()).isEqualTo("proc-001");
        assertThat(vo.getCurhandler()).isEqualTo("100,200");
        assertThat(vo.getSn()).isEqualTo("SN-001");
        assertThat(vo.getUrgency()).isEqualTo("1");
        assertThat(vo.getStartdate()).isEqualTo(CREATE_TIME.toString());
        assertThat(vo.getStatus()).isEqualTo(1);
        assertThat(vo.getHoldUpStatus()).isEqualTo(0);
        assertThat(vo.getTimeOutStatus()).isEqualTo(0);
        assertThat(vo.getDeleteStatus()).isEqualTo(0);
        assertThat(vo.getBusinessKey()).isEqualTo("bk-001");
        assertThat(vo.getBusinessType()).isEqualTo("bt-001");
        assertThat(vo.getTenantId()).isEqualTo(9L);
        assertThat(vo.getStarter()).isEqualTo("200");
        assertThat(vo.getStarterName()).isEqualTo("lisi");
        assertThat(vo.getUserName()).isEqualTo("张三");
        assertThat(vo.getIsru()).isTrue();
        assertThat(vo.getAppConfigurationButton()).isEqualTo("[]");
        assertThat(vo.getLinkageButton()).isNull();

        List<Map<String, Object>> buttons = objectMapper.readValue(vo.getAppConventionButton(),
                objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
        assertThat(buttons).hasSize(5);
        assertThat(buttons.get(0)).containsEntry("label", "办理").containsEntry("value", true);
        assertThat(buttons.get(3)).containsEntry("label", "收回").containsEntry("value", false);
    }

    @Test
    @DisplayName("enrichTasks：name 非空白时 instName 优先取 name；status=3 → isru=false、收回按钮放开")
    void 列表富化标题优先与已结束口径() throws Exception {
        when(taskSupportService.resolveCurrentUserId("u")).thenReturn("u");
        when(stepSignUserRepository.listByUserId("u")).thenReturn(List.of(signRow(TASK_ID, INST_ID, "100")));
        givenEnrichDeps(instInfo("实例标题", "流程A", 3));

        TaskVO vo = service.getMyTasks("u").get(0);

        assertThat(vo.getInstName()).isEqualTo("实例标题");
        assertThat(vo.getProcessName()).isEqualTo("流程A");
        assertThat(vo.getIsru()).isFalse();
        List<Map<String, Object>> buttons = objectMapper.readValue(vo.getAppConventionButton(),
                objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
        assertThat(buttons.get(0)).containsEntry("label", "办理").containsEntry("value", false);
        assertThat(buttons.get(3)).containsEntry("label", "收回").containsEntry("value", true);
    }

    @Test
    @DisplayName("enrichTasks：查无实例时只保留基础字段，userName 回退 userId 本身")
    void 列表富化实例缺失兜底() {
        when(taskSupportService.resolveCurrentUserId("u")).thenReturn("u");
        when(stepSignUserRepository.listByUserId("u")).thenReturn(List.of(signRow(TASK_ID, INST_ID, "100")));
        when(instInfoRepository.findByInstIds(anyList())).thenReturn(List.of());
        when(sysUserRepository.findByUserIds(anyList())).thenReturn(List.of());
        when(instStepQueryRepository.findCurrentStepsByInstIds(anyList())).thenReturn(List.of());
        when(stepOperationConfigService.getConfigsByDefinitionIds(anyList())).thenReturn(Map.of());

        TaskVO vo = service.getMyTasks("u").get(0);

        assertThat(vo.getInstName()).isNull();
        assertThat(vo.getUserName()).isEqualTo("100");
        assertThat(vo.getIsru()).isNull();
    }

    @Test
    @DisplayName("getTaskDetailForHandle：dealStatus 非 null→pending、实例缺失→名称字段 null")
    void 任务办理详情组装口径() {
        StepSignUser task = signRow(TASK_ID, INST_ID, "100");
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(task);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        when(flowableEngineGateway.getTaskVariables(TASK_ID)).thenReturn(Map.of("k", "v"));
        when(flowableEngineGateway.getProcessTraceSvg(INST_ID)).thenReturn("<svg/>");
        when(opinionRepository.findByInstId(INST_ID)).thenReturn(List.of());
        when(taskSupportService.getUserNameById("100")).thenReturn("张三");

        TaskDetailDTO dto = service.getTaskDetailForHandle(TASK_ID);

        assertThat(dto.getTaskId()).isEqualTo(TASK_ID);
        assertThat(dto.getInstanceId()).isEqualTo(INST_ID);
        assertThat(dto.getInstanceName()).isNull();
        assertThat(dto.getStatus()).isEqualTo("pending");
        assertThat(dto.getProcessVariables()).containsEntry("k", "v");
        assertThat(dto.getTraceSvg()).isEqualTo("<svg/>");
        assertThat(dto.getHistoryList()).isEmpty();
    }

    @Test
    @DisplayName("diagnoseFlowData：全空时 issues 四条文案逐字、healthy=false")
    void 诊断报告空态文案锁定() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of());
        when(instStepQueryRepository.findByInstId(INST_ID)).thenReturn(List.of());
        when(opinionRepository.findByInstId(INST_ID)).thenReturn(List.of());
        when(processOperateLogRepository.countByProcessInstanceId(INST_ID)).thenReturn(0L);

        Map<String, Object> report = service.diagnoseFlowData(INST_ID);

        assertThat(report.get("instId")).isEqualTo(INST_ID);
        assertThat(report.get("step_sign_user.count")).isEqualTo(0);
        assertThat(report.get("inst_step.count")).isEqualTo(0);
        assertThat(report.get("inst_step.finished")).isEqualTo(0L);
        assertThat(report.get("inst_step.pending")).isEqualTo(0L);
        assertThat(report.get("opinion.count")).isEqualTo(0);
        assertThat(report.get("operate_log.count")).isEqualTo(0);
        assertThat(report.get("healthy")).isEqualTo(false);
        @SuppressWarnings("unchecked")
        List<String> issues = (List<String>) report.get("issues");
        assertThat(issues).containsExactly(
                "fe_wf_inst_info: 记录不存在",
                "fe_wf_step_sign_user: 没有任何待办记录",
                "fe_wf_inst_step: 无任何已完成记录（步骤条会卡在'申请'）",
                "fe_wf_operate_log: 没有任何操作日志");
    }

    @Test
    @DisplayName("diagnoseFlowData：实例存在时输出 status/current_step_name，finished/pending 按 dealTime 统计")
    void 诊断报告实例存在口径() {
        InstInfo info = instInfo("标题", "流程A", 1);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(info));
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of(signRow(TASK_ID, INST_ID, "100")));
        InstStepDetail finished = new InstStepDetail();
        finished.setDealTime(CREATE_TIME);
        InstStepDetail pending = new InstStepDetail();
        when(instStepQueryRepository.findByInstId(INST_ID)).thenReturn(List.of(finished, pending));
        when(opinionRepository.findByInstId(INST_ID)).thenReturn(List.of(new Opinion()));
        when(processOperateLogRepository.countByProcessInstanceId(INST_ID)).thenReturn(0L);

        Map<String, Object> report = service.diagnoseFlowData(INST_ID);

        assertThat(report.get("inst_info.status")).isEqualTo(1);
        assertThat(report.get("inst_info.current_step_name")).isEqualTo("步骤一");
        assertThat(report.get("step_sign_user.count")).isEqualTo(1);
        assertThat(report.get("inst_step.count")).isEqualTo(2);
        assertThat(report.get("inst_step.finished")).isEqualTo(1L);
        assertThat(report.get("inst_step.pending")).isEqualTo(1L);
        assertThat(report.get("opinion.count")).isEqualTo(1);
        assertThat(report.get("operate_log.count")).isEqualTo(0);
    }
}