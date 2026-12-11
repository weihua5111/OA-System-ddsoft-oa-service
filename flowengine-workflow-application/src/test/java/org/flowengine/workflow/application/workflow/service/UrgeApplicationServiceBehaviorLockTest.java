package org.flowengine.workflow.application.workflow.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.application.workflow.dto.UrgeRequest;
import org.flowengine.workflow.application.workflow.dto.UrgeResult;
import org.flowengine.workflow.application.workflow.dto.UrgeSingleRequest;
import org.flowengine.workflow.application.workflow.vo.UrgeRecordVO;
import org.flowengine.workflow.domain.enums.UrgeResultEnum;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.WfUrgeRecord;
import org.flowengine.workflow.domain.model.urge.UrgeRecord;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.WfUrgeRecordRepository;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.task.api.Task;
import org.flowable.task.api.TaskQuery;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;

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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link UrgeApplicationService} 行为锁定测试（AD-002 第七批端口化先行）。
 *
 * <p>端口化前锁住现状：实例不存在/流程已结束/无待办人的失败文案逐字、
 * 待办人去重与空白过滤、流程变量取名兜底、首任务步骤信息传递、
 * SUCCESS 才通知+递增催办次数、结果文案与详情映射、催办状态限流（Redis key 口径）、
 * 催办历史分组聚合与空值排序、通知失败吞掉不阻断。
 * 端口化只允许替换注入类型，断言不得改动。
 * 第七批端口化后：mock 类型已换为 domain 端口（死引用 FlowableEngineService 已删），断言与端口化前逐字一致。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("UrgeApplicationService 行为锁定")
@Tag("dev")
class UrgeApplicationServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final String URGE_USER = "1001";
    private static final String URGE_USER_NAME = "张三";

    @Mock
    private WfUrgeRecordRepository wfUrgeRecordRepository;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private RuntimeService runtimeService;
    @Mock
    private TaskService taskService;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private NotificationApplicationService notificationApplicationService;
    @Mock
    private StringRedisTemplate redisTemplate;

    @InjectMocks
    private UrgeApplicationService service;

    private static InstInfo inst(Integer status) {
        InstInfo po = new InstInfo();
        po.setInstId(INST_ID);
        po.setStatus(status);
        po.setProcId("proc-001");
        po.setProcKey("leaveProcess");
        po.setName("请假申请");
        po.setProcessName("请假流程");
        po.setUrgency("urgent");
        return po;
    }

    private static Task task(String id, String assignee, String stepId, String name) {
        Task t = mock(Task.class);
        when(t.getId()).thenReturn(id);
        when(t.getAssignee()).thenReturn(assignee);
        when(t.getTaskDefinitionKey()).thenReturn(stepId);
        when(t.getName()).thenReturn(name);
        return t;
    }

    private TaskQuery stubQuery() {
        TaskQuery q = mock(TaskQuery.class);
        when(taskService.createTaskQuery()).thenReturn(q);
        when(q.processInstanceId(anyString())).thenReturn(q);
        when(q.taskAssignee(anyString())).thenReturn(q);
        when(q.active()).thenReturn(q);
        return q;
    }

    private static WfUrgeRecord recordPo(String urgeUser, String target, LocalDateTime time) {
        WfUrgeRecord po = new WfUrgeRecord();
        po.setId(1L);
        po.setInstId(INST_ID);
        po.setProcId("proc-001");
        po.setProcKey("leaveProcess");
        po.setUrgeUserId(urgeUser);
        po.setUrgeUserName("张三");
        po.setTargetUserId(target);
        po.setTargetUserName("李四");
        po.setUrgeType("SINGLE");
        po.setUrgeTime(time);
        po.setCreateTime(time);
        po.setDelFlag(0);
        return po;
    }

    // ==================== urgeAllUsers ====================

    @Test
    @DisplayName("催办全部：实例不存在异常文案逐字")
    void 催办全部实例不存在() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.urgeAllUsers(new UrgeRequest(INST_ID, null), URGE_USER, URGE_USER_NAME))
                .isInstanceOf(ServiceException.class)
                .hasMessage("流程实例不存在: " + INST_ID);
    }

    @Test
    @DisplayName("催办全部：流程已结束返回失败与空详情")
    void 催办全部流程已结束() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(3)));

        UrgeResult result = service.urgeAllUsers(new UrgeRequest(INST_ID, null), URGE_USER, URGE_USER_NAME);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).isEqualTo("流程已结束，无法催办");
        assertThat(result.getSuccessCount()).isZero();
        assertThat(result.getDetails()).isEmpty();
    }

    @Test
    @DisplayName("催办全部：无待办人返回失败文案")
    void 催办全部无待办人() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        TaskQuery q = stubQuery();
        when(q.list()).thenReturn(List.of());

        UrgeResult result = service.urgeAllUsers(new UrgeRequest(INST_ID, null), URGE_USER, URGE_USER_NAME);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).isEqualTo("当前没有待办人");
        assertThat(result.getDetails()).isEmpty();
    }

    @Test
    @DisplayName("催办全部：办理人去重、空白过滤、变量取名与异常兜底、首任务步骤信息")
    void 催办全部去重取名与步骤信息() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        TaskQuery q = stubQuery();
        Task t1 = task("task-1", "2001", "step-1", "部门审批");
        Task t2 = task("task-2", "2001", "step-2", "重复办理人");
        Task t3 = task("task-3", "  ", "step-3", "空白办理人");
        Task t4 = task("task-4", "2002", "step-4", "财务审批");
        when(q.list()).thenReturn(List.of(t1, t2, t3, t4));
        when(runtimeService.getVariables(INST_ID)).thenReturn(Map.of("user_2001_name", "李四"));

        when(wfUrgeRecordRepository.urgeAllUsers(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyList(), anyList()))
                .thenReturn(List.of(new UrgeRecord("2001", "李四", UrgeResultEnum.SUCCESS, "催办成功")));

        UrgeResult result = service.urgeAllUsers(new UrgeRequest(INST_ID, null), URGE_USER, URGE_USER_NAME);

        assertThat(result.isSuccess()).isTrue();
        // 首任务步骤信息 + 去重后的办理人/姓名（2002 无变量名兜底为 userId）
        verify(wfUrgeRecordRepository).urgeAllUsers(
                eq(INST_ID), eq("proc-001"), eq("leaveProcess"),
                eq("step-1"), eq("部门审批"), eq("task-1"),
                eq(URGE_USER), eq(URGE_USER_NAME),
                eq(List.of("2001", "2002")), eq(List.of("李四", "2002")));
    }

    @Test
    @DisplayName("催办全部：变量查询异常时姓名兜底为办理人ID")
    void 催办全部变量异常兜底() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        TaskQuery q = stubQuery();
        Task t1 = task("task-1", "2001", "step-1", "部门审批");
        when(q.list()).thenReturn(List.of(t1));
        when(runtimeService.getVariables(INST_ID)).thenThrow(new RuntimeException("engine down"));
        when(wfUrgeRecordRepository.urgeAllUsers(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyList(), anyList()))
                .thenReturn(List.of(new UrgeRecord("2001", "2001", UrgeResultEnum.SUCCESS, "催办成功")));

        UrgeResult result = service.urgeAllUsers(new UrgeRequest(INST_ID, null), URGE_USER, URGE_USER_NAME);

        assertThat(result.isSuccess()).isTrue();
        verify(wfUrgeRecordRepository).urgeAllUsers(
                eq(INST_ID), eq("proc-001"), eq("leaveProcess"),
                eq("step-1"), eq("部门审批"), eq("task-1"),
                eq(URGE_USER), eq(URGE_USER_NAME),
                eq(List.of("2001")), eq(List.of("2001")));
    }

    @Test
    @DisplayName("催办全部：SUCCESS 才通知并递增催办次数，结果文案与详情逐字")
    void 催办全部成功通知与计数() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        TaskQuery q = stubQuery();
        Task t1 = task("task-1", "2001", "step-1", "部门审批");
        when(q.list()).thenReturn(List.of(t1));
        when(runtimeService.getVariables(INST_ID)).thenReturn(Map.of());
        when(wfUrgeRecordRepository.urgeAllUsers(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyList(), anyList()))
                .thenReturn(List.of(
                        new UrgeRecord("2001", "李四", UrgeResultEnum.SUCCESS, "催办成功"),
                        new UrgeRecord("2002", "王五", UrgeResultEnum.SKIPPED, "催办间隔限制，请5分钟后重试")));

        UrgeResult result = service.urgeAllUsers(new UrgeRequest(INST_ID, null), URGE_USER, URGE_USER_NAME);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getMessage()).isEqualTo("催办完成，成功1人，失败1人");
        assertThat(result.getSuccessCount()).isEqualTo(1);
        assertThat(result.getDetails()).hasSize(2);
        UrgeResult.UrgeDetail first = result.getDetails().get(0);
        assertThat(first.getTargetUserId()).isEqualTo("2001");
        assertThat(first.getTargetUserName()).isEqualTo("李四");
        assertThat(first.getResultCode()).isEqualTo("SUCCESS");
        assertThat(first.getResultDesc()).isEqualTo("催办成功");
        assertThat(first.getMessage()).isEqualTo("催办成功");
        UrgeResult.UrgeDetail second = result.getDetails().get(1);
        assertThat(second.getResultCode()).isEqualTo("SKIPPED");
        assertThat(second.getResultDesc()).isEqualTo("跳过-已在流程中");

        verify(notificationApplicationService).sendUrgeNotification(
                eq("2001"), eq(INST_ID), isNull(), eq("催办提醒"),
                eq("您有待办流程需要处理：请假申请"));
        verify(stepSignUserRepository).incrementUrgeNum(INST_ID, "2001");
        verify(stepSignUserRepository, never()).incrementUrgeNum(INST_ID, "2002");
    }

    @Test
    @DisplayName("催办全部：通知失败吞掉不阻断催办结果")
    void 催办全部通知失败不阻断() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        TaskQuery q = stubQuery();
        Task t1 = task("task-1", "2001", "step-1", "部门审批");
        when(q.list()).thenReturn(List.of(t1));
        when(runtimeService.getVariables(INST_ID)).thenReturn(Map.of());
        when(wfUrgeRecordRepository.urgeAllUsers(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyList(), anyList()))
                .thenReturn(List.of(new UrgeRecord("2001", "李四", UrgeResultEnum.SUCCESS, "催办成功")));
        doThrow(new RuntimeException("notify down")).when(notificationApplicationService)
                .sendUrgeNotification(anyString(), anyString(), any(), anyString(), anyString());

        UrgeResult result = service.urgeAllUsers(new UrgeRequest(INST_ID, null), URGE_USER, URGE_USER_NAME);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getSuccessCount()).isEqualTo(1);
        verify(stepSignUserRepository).incrementUrgeNum(INST_ID, "2001");
    }

    @Test
    @DisplayName("催办全部：实例名为空时通知内容兜底流程名")
    void 催办全部通知内容兜底流程名() {
        InstInfo noName = inst(2);
        noName.setName(null);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(noName));
        TaskQuery q = stubQuery();
        Task t1 = task("task-1", "2001", "step-1", "部门审批");
        when(q.list()).thenReturn(List.of(t1));
        when(runtimeService.getVariables(INST_ID)).thenReturn(Map.of());
        when(wfUrgeRecordRepository.urgeAllUsers(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyList(), anyList()))
                .thenReturn(List.of(new UrgeRecord("2001", "李四", UrgeResultEnum.SUCCESS, "催办成功")));

        service.urgeAllUsers(new UrgeRequest(INST_ID, null), URGE_USER, URGE_USER_NAME);

        verify(notificationApplicationService).sendUrgeNotification(
                eq("2001"), eq(INST_ID), isNull(), eq("催办提醒"),
                eq("您有待办流程需要处理：请假流程"));
    }

    // ==================== urgeSingleUser ====================

    @Test
    @DisplayName("单独催办：实例不存在异常文案逐字")
    void 单独催办实例不存在() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.urgeSingleUser(
                new UrgeSingleRequest(INST_ID, "2001", "李四", "请尽快"), URGE_USER, URGE_USER_NAME))
                .isInstanceOf(ServiceException.class)
                .hasMessage("流程实例不存在: " + INST_ID);
    }

    @Test
    @DisplayName("单独催办：流程已结束返回失败")
    void 单独催办流程已结束() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(3)));

        UrgeResult result = service.urgeSingleUser(
                new UrgeSingleRequest(INST_ID, "2001", "李四", null), URGE_USER, URGE_USER_NAME);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).isEqualTo("流程已结束，无法催办");
    }

    @Test
    @DisplayName("单独催办：无活动任务时步骤信息三参为 null")
    void 单独催办无任务步骤信息为null() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        TaskQuery q = stubQuery();
        when(q.singleResult()).thenReturn(null);
        when(wfUrgeRecordRepository.urgeSingleUser(anyString(), anyString(), anyString(), any(), any(), any(),
                anyString(), anyString(), anyString(), anyString(), any()))
                .thenReturn(new UrgeRecord("2001", "李四", UrgeResultEnum.SUCCESS, "催办成功"));

        UrgeResult result = service.urgeSingleUser(
                new UrgeSingleRequest(INST_ID, "2001", "李四", "请尽快"), URGE_USER, URGE_USER_NAME);

        assertThat(result.isSuccess()).isTrue();
        verify(wfUrgeRecordRepository).urgeSingleUser(
                eq(INST_ID), eq("proc-001"), eq("leaveProcess"),
                isNull(), isNull(), isNull(),
                eq(URGE_USER), eq(URGE_USER_NAME),
                eq("2001"), eq("李四"), eq("请尽快"));
    }

    @Test
    @DisplayName("单独催办：成功时通知并返回成功计数 1 与详情")
    void 单独催办成功通知与结果() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        TaskQuery q = stubQuery();
        Task t1 = task("task-1", "2001", "step-1", "部门审批");
        when(q.singleResult()).thenReturn(t1);
        when(wfUrgeRecordRepository.urgeSingleUser(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString(), any()))
                .thenReturn(new UrgeRecord("2001", "李四", UrgeResultEnum.SUCCESS, "催办成功"));

        UrgeResult result = service.urgeSingleUser(
                new UrgeSingleRequest(INST_ID, "2001", "李四", null), URGE_USER, URGE_USER_NAME);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getMessage()).isEqualTo("催办成功");
        assertThat(result.getSuccessCount()).isEqualTo(1);
        assertThat(result.getDetails()).hasSize(1);
        assertThat(result.getDetails().get(0).getResultCode()).isEqualTo("SUCCESS");
        verify(wfUrgeRecordRepository).urgeSingleUser(
                eq(INST_ID), eq("proc-001"), eq("leaveProcess"),
                eq("step-1"), eq("部门审批"), eq("task-1"),
                eq(URGE_USER), eq(URGE_USER_NAME),
                eq("2001"), eq("李四"), isNull());
        verify(notificationApplicationService).sendUrgeNotification(
                eq("2001"), eq(INST_ID), isNull(), eq("催办提醒"),
                eq("您有待办流程需要处理：请假申请"));
    }

    @Test
    @DisplayName("单独催办：SKIPPED 不通知、成功计数 0、success=false")
    void 单独催办跳过不通知() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        TaskQuery q = stubQuery();
        Task t1 = task("task-1", "2001", "step-1", "部门审批");
        when(q.singleResult()).thenReturn(t1);
        when(wfUrgeRecordRepository.urgeSingleUser(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString(), any()))
                .thenReturn(new UrgeRecord("2001", "李四", UrgeResultEnum.SKIPPED, "催办间隔限制，请2分钟后重试"));

        UrgeResult result = service.urgeSingleUser(
                new UrgeSingleRequest(INST_ID, "2001", "李四", null), URGE_USER, URGE_USER_NAME);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).isEqualTo("催办间隔限制，请2分钟后重试");
        assertThat(result.getSuccessCount()).isZero();
        verify(notificationApplicationService, never()).sendUrgeNotification(
                anyString(), anyString(), any(), anyString(), anyString());
    }

    // ==================== 记录查询 ====================

    @Test
    @DisplayName("催办记录：PO→VO 字段映射（urgeType 非数字转 null、urgeId/message/updateTime 恒 null）")
    void 催办记录字段映射() {
        LocalDateTime time = LocalDateTime.of(2026, 12, 1, 10, 0);
        when(wfUrgeRecordRepository.findByInstId(INST_ID)).thenReturn(List.of(recordPo(URGE_USER, "2001", time)));

        List<UrgeRecordVO> vos = service.getUrgeRecords(INST_ID);

        assertThat(vos).hasSize(1);
        UrgeRecordVO vo = vos.get(0);
        assertThat(vo.getId()).isEqualTo(1L);
        assertThat(vo.getInstId()).isEqualTo(INST_ID);
        assertThat(vo.getProcId()).isEqualTo("proc-001");
        assertThat(vo.getProcKey()).isEqualTo("leaveProcess");
        assertThat(vo.getUrgeUserId()).isEqualTo(URGE_USER);
        assertThat(vo.getUrgeUserName()).isEqualTo("张三");
        assertThat(vo.getTargetUserId()).isEqualTo("2001");
        assertThat(vo.getTargetUserName()).isEqualTo("李四");
        assertThat(vo.getUrgeTime()).isEqualTo(time);
        assertThat(vo.getCreateTime()).isEqualTo(time);
        assertThat(vo.getDelFlag()).isZero();
        assertThat(vo.getUrgeType()).isNull();
        assertThat(vo.getUrgeId()).isNull();
        assertThat(vo.getMessage()).isNull();
        assertThat(vo.getUpdateTime()).isNull();
    }

    @Test
    @DisplayName("最近催办记录：limit 原样转交")
    void 最近催办记录limit转交() {
        when(wfUrgeRecordRepository.findRecentByInstId(INST_ID, 5)).thenReturn(List.of());

        assertThat(service.getRecentUrgeRecords(INST_ID, 5)).isEmpty();
        verify(wfUrgeRecordRepository).findRecentByInstId(INST_ID, 5);
    }

    // ==================== 催办状态 ====================

    @Test
    @DisplayName("催办状态：只统计本人记录、最近时间取最大、限流时下次时间为 +60 分钟")
    void 催办状态统计与限流() {
        LocalDateTime t1 = LocalDateTime.of(2026, 12, 1, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 12, 2, 10, 0);
        when(wfUrgeRecordRepository.findByInstId(INST_ID)).thenReturn(List.of(
                recordPo(URGE_USER, "2001", t1),
                recordPo(URGE_USER, "2002", t2),
                recordPo("9999", "2001", t2)));
        when(redisTemplate.hasKey("workflow:urge:limit:global:" + INST_ID + ":" + URGE_USER)).thenReturn(true);

        UrgeApplicationService.UrgeStatusResult status = service.getUrgeStatus(INST_ID, URGE_USER);

        assertThat(status.lastUrgeTime()).isEqualTo(t2);
        assertThat(status.totalUrgeCount()).isEqualTo(2);
        assertThat(status.canUrge()).isFalse();
        assertThat(status.nextUrgeTime()).isEqualTo(t2.plusMinutes(60));
    }

    @Test
    @DisplayName("催办状态：无记录且未限流时可催办、下次时间为 null")
    void 催办状态无记录可催办() {
        when(wfUrgeRecordRepository.findByInstId(INST_ID)).thenReturn(List.of());
        when(redisTemplate.hasKey(anyString())).thenReturn(false);

        UrgeApplicationService.UrgeStatusResult status = service.getUrgeStatus(INST_ID, URGE_USER);

        assertThat(status.lastUrgeTime()).isNull();
        assertThat(status.totalUrgeCount()).isZero();
        assertThat(status.canUrge()).isTrue();
        assertThat(status.nextUrgeTime()).isNull();
    }

    // ==================== 催办历史 ====================

    @Test
    @DisplayName("催办历史：按催办人-被催办人分组聚合、按最近时间降序、空时间排最后")
    void 催办历史分组聚合与排序() {
        LocalDateTime t1 = LocalDateTime.of(2026, 12, 1, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 12, 2, 10, 0);
        WfUrgeRecord nullTime = recordPo(URGE_USER, "2003", null);
        when(wfUrgeRecordRepository.findByInstId(INST_ID)).thenReturn(List.of(
                recordPo(URGE_USER, "2001", t1),
                recordPo(URGE_USER, "2001", t2),
                recordPo(URGE_USER, "2002", t1),
                nullTime));

        List<UrgeApplicationService.UrgeHistoryResult> history = service.getUrgeHistory(INST_ID);

        assertThat(history).hasSize(3);
        assertThat(history.get(0).toUserId()).isEqualTo("2001");
        assertThat(history.get(0).urgeCount()).isEqualTo(2);
        assertThat(history.get(0).lastUrgeTime()).isEqualTo(t2);
        assertThat(history.get(0).fromUserId()).isEqualTo(URGE_USER);
        assertThat(history.get(0).fromUserName()).isEqualTo("张三");
        assertThat(history.get(0).toUserName()).isEqualTo("李四");
        assertThat(history.get(1).toUserId()).isEqualTo("2002");
        assertThat(history.get(1).lastUrgeTime()).isEqualTo(t1);
        assertThat(history.get(2).toUserId()).isEqualTo("2003");
        assertThat(history.get(2).lastUrgeTime()).isNull();
    }

    @Test
    @DisplayName("催办历史：无记录返回空列表")
    void 催办历史无记录() {
        when(wfUrgeRecordRepository.findByInstId(INST_ID)).thenReturn(null);
        assertThat(service.getUrgeHistory(INST_ID)).isEmpty();
    }
}