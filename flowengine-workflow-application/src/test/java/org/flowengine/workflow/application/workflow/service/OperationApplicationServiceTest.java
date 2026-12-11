package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link OperationApplicationService} 行为锁定测试（AD-002 第四批端口化先行）。
 *
 * <p>端口化前锁住当前行为：催办的目标人筛选口径（当前步骤 + deal_status=0 + 去重）、
 * 兜底口径（全实例未办 + 去重）、默认催办文案「请尽快处理」、加签的异常顺序与文案、
 * 审批历史的字段映射（opinionType 为 Integer 原样透传、createTime.toString()）。
 * 端口化只允许替换注入类型，断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OperationApplicationService 行为锁定")
@Tag("dev")
class OperationApplicationServiceTest {

    private static final String TASK_ID = "task-001";
    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "step-001";

    @Mock
    private TaskApplicationService taskApplicationService;
    @Mock
    private SendMsgApplicationService sendMsgApplicationService;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private OpinionMapper opinionMapper;

    @InjectMocks
    private OperationApplicationService service;

    private static StepSignUser row(String stepId, Integer dealStatus, String userId) {
        StepSignUser po = new StepSignUser();
        po.setInstid(INST_ID);
        po.setStepid(stepId);
        po.setDealStatus(dealStatus);
        po.setUserId(userId);
        return po;
    }

    @Test
    @DisplayName("urge：taskId 命中时只催当前步骤未办人，同人去重，已办/他步骤/空步骤不催")
    void urge_should_target_pending_users_of_current_step_distinct() {
        StepSignUser task = row(STEP_ID, 0, "1001");
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(task);
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of(
                row(STEP_ID, 0, "1001"),
                row(STEP_ID, 0, "1001"),   // 同人重复行 → 去重
                row(STEP_ID, 1, "1002"),   // 已办 → 不催
                row("step-002", 0, "1003"),// 他步骤 → 不催
                row(null, 0, "1004")));    // 空步骤 → 不催

        service.urge(TASK_ID, INST_ID, 9L, "抓紧");

        verify(sendMsgApplicationService).sendUrgeMsg(INST_ID, STEP_ID, List.of("1001"), "抓紧", "9");
        verify(stepSignUserRepository).findByTaskId(TASK_ID);
        verify(stepSignUserRepository).listByInstId(INST_ID);
        verifyNoMoreInteractions(stepSignUserRepository);
    }

    @Test
    @DisplayName("urge：当前步骤无人未办且 instId 非空时，兜底催全实例未办人（去重）")
    void urge_should_fallback_to_instance_pending_users() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(row(STEP_ID, 0, "1001"));
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of(
                row(STEP_ID, 1, "1001"),    // 当前步骤全已办
                row("step-002", 0, "1002"),
                row("step-002", 0, "1002"),
                row(null, 0, "1003")));     // 兜底不看步骤，空步骤也催

        service.urge(TASK_ID, INST_ID, 9L, null);

        // 兜底口径不带 stepId 过滤；opinion 为 null 时落默认文案；stepId 仍取任务行
        verify(sendMsgApplicationService).sendUrgeMsg(INST_ID, STEP_ID, List.of("1002", "1003"), "请尽快处理", "9");
    }

    @Test
    @DisplayName("urge：taskId 为空时直接走实例兜底；taskId 未命中任务行同理")
    void urge_should_fallback_when_task_missing() {
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of(row(STEP_ID, 0, "1001")));

        service.urge(null, INST_ID, 9L, "催一下");

        // taskId 为空不查任务行；stepId 保持 null
        verify(stepSignUserRepository, never()).findByTaskId(anyString());
        verify(sendMsgApplicationService).sendUrgeMsg(INST_ID, null, List.of("1001"), "催一下", "9");
    }

    @Test
    @DisplayName("urge：taskId 未命中且 instId 为 null 时不发消息（只 warn）")
    void urge_should_not_send_when_no_targets_and_no_inst_id() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(null);

        service.urge(TASK_ID, null, 9L, "催");

        verifyNoInteractions(sendMsgApplicationService);
    }

    @Test
    @DisplayName("urge：全实例无人未办时不发消息")
    void urge_should_not_send_when_all_dealt() {
        when(stepSignUserRepository.listByInstId(INST_ID)).thenReturn(List.of(row(STEP_ID, 1, "1001")));

        service.urge("", INST_ID, 9L, "催");

        verifyNoInteractions(sendMsgApplicationService);
    }

    @Test
    @DisplayName("sign：加签人员为空先抛「加签人员不能为空」，不查任务")
    void sign_should_reject_empty_assignees_first() {
        assertThatThrownBy(() -> service.sign(TASK_ID, List.of(), "parallel", 9L, "意见"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("加签人员不能为空");
        assertThatThrownBy(() -> service.sign(TASK_ID, null, "parallel", 9L, "意见"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("加签人员不能为空");
        verifyNoInteractions(stepSignUserRepository, taskApplicationService);
    }

    @Test
    @DisplayName("sign：任务不存在抛「任务不存在: {taskId}」")
    void sign_should_reject_missing_task() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.sign(TASK_ID, List.of(1002L), "parallel", 9L, "意见"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务不存在: " + TASK_ID);
        verifyNoInteractions(taskApplicationService);
    }

    @Test
    @DisplayName("sign：取第一个办理人；signType 含 seq 走 sequential，否则 parallel（null 亦然）")
    void sign_should_use_first_assignee_and_map_sign_type() {
        StepSignUser task = row(STEP_ID, 0, "1001");
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(task);

        service.sign(TASK_ID, List.of(1002L, 1003L), "sequential", 9L, "意见");
        verify(taskApplicationService).addSign(INST_ID, STEP_ID, "1002", "sequential", "9");

        service.sign(TASK_ID, List.of(1002L), "parallel", 9L, "意见");
        service.sign(TASK_ID, List.of(1002L), null, 9L, "意见");
        // 显式 parallel 与 null 缺省都落 parallel，共两次
        verify(taskApplicationService, org.mockito.Mockito.times(2))
                .addSign(INST_ID, STEP_ID, "1002", "parallel", "9");
    }

    @Test
    @DisplayName("backToPrevious：委托 rejectTask(taskId, opinion, userId 字符串)")
    void backToPrevious_should_delegate_reject() {
        service.backToPrevious(TASK_ID, 9L, "退回意见", "reject");

        verify(taskApplicationService).rejectTask(TASK_ID, "退回意见", "9");
        verifyNoMoreInteractions(taskApplicationService);
    }

    @Test
    @DisplayName("delegate：委托 delegateTask(taskId, 受托人, 操作人)")
    void delegate_should_delegate() {
        service.delegate(TASK_ID, 1002L, 9L, "委托意见");

        verify(taskApplicationService).delegateTask(TASK_ID, "1002", "9");
        verifyNoMoreInteractions(taskApplicationService);
    }

    @Test
    @DisplayName("getApprovalHistory：字段逐个映射；opinionType Integer 原样；createTime.toString()，null 保持 null")
    void getApprovalHistory_should_map_legacy_fields() {
        OpinionPO o = new OpinionPO();
        o.setOpinionId("op-001");
        o.setInstId(INST_ID);
        o.setStepId(STEP_ID);
        o.setContent("同意");
        o.setOpinionType(1);
        o.setUserId("1001");
        o.setCreateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        OpinionPO noTime = new OpinionPO();
        noTime.setOpinionId("op-002");
        when(opinionMapper.selectByInstId(INST_ID)).thenReturn(List.of(o, noTime));

        List<Map<String, Object>> rows = service.getApprovalHistory(INST_ID);

        assertThat(rows).hasSize(2);
        Map<String, Object> m = rows.get(0);
        assertThat(m.get("opinionId")).isEqualTo("op-001");
        assertThat(m.get("instId")).isEqualTo(INST_ID);
        assertThat(m.get("stepId")).isEqualTo(STEP_ID);
        assertThat(m.get("content")).isEqualTo("同意");
        assertThat(m.get("opinionType")).isEqualTo(1);
        assertThat(m.get("userId")).isEqualTo("1001");
        assertThat(m.get("createTime")).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0).toString());
        assertThat(rows.get(1).get("createTime")).isNull();
        assertThat(rows.get(1).get("opinionType")).isNull();
    }
}