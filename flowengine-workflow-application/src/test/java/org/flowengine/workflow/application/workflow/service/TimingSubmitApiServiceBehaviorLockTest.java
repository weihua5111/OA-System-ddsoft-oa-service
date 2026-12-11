package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.TimingSubmitRequest;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitResponse;
import org.flowengine.workflow.application.workflow.vo.TimingSubmitMyListVO;
import org.flowengine.workflow.application.workflow.vo.TimingSubmitPageVO;
import org.flowengine.workflow.application.workflow.vo.TimingSubmitStatusVO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.instance.InstTimingSubmit;
import org.flowengine.workflow.domain.model.instance.TimingSubmitMyListRow;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.InstTimingSubmitRepository;
import org.flowengine.workflow.domain.repository.TimingSubmitMyListRepository;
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

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link TimingSubmitApiService} 行为锁定测试（AD-002 第七批端口化先行）。
 *
 * <p>端口化前锁住现状：设置/取消/状态查询/我的列表/执行提交五条链路的
 * 失败文案逐字、落库列集（含 tenantId/createBy/delFlag）、操作日志 11 参原样
 * （含存量参数错位口径，不修）、日志失败吞掉不阻断、状态文本映射与分页偏移。
 * 端口化只允许替换注入类型，断言不得改动。
 * 第七批端口化后：mock 类型已换为 domain 端口，断言与端口化前逐字一致。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("TimingSubmitApiService 行为锁定")
@Tag("dev")
class TimingSubmitApiServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final String TASK_ID = "task-001";
    private static final String STEP_ID = "step-001";
    private static final String USER_ID = "1001";
    private static final LocalDateTime FUTURE = LocalDateTime.now().plusHours(2);

    @Mock
    private InstTimingSubmitRepository instTimingSubmitRepository;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private TimingSubmitMyListRepository timingSubmitMyListRepository;
    @Mock
    private ProcessOperateLogService processOperateLogService;

    @InjectMocks
    private TimingSubmitApiService service;

    private static InstInfo inst(Integer status) {
        InstInfo po = new InstInfo();
        po.setInstId(INST_ID);
        po.setStatus(status);
        po.setProcId("proc-001");
        po.setTenantId(7L);
        return po;
    }

    private static TimingSubmitRequest request() {
        return new TimingSubmitRequest(USER_ID, STEP_ID, TASK_ID, FUTURE, "同意");
    }

    private static InstTimingSubmit submitPo(Long id, Integer status) {
        InstTimingSubmit po = new InstTimingSubmit();
        po.setId(id);
        po.setInstId(INST_ID);
        po.setTaskId(TASK_ID);
        po.setStepId(STEP_ID);
        po.setStatus(status);
        po.setSubmitTime(FUTURE);
        po.setRemark("同意");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        return po;
    }

    // ==================== setTimingSubmit ====================

    @Test
    @DisplayName("设置：实例不存在失败文案逐字")
    void 设置实例不存在失败文案() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        TimingSubmitResponse resp = service.setTimingSubmit(INST_ID, request());

        assertThat(resp.success()).isFalse();
        assertThat(resp.message()).isEqualTo("流程实例不存在: " + INST_ID);
        verify(instTimingSubmitRepository, never()).insert(any(InstTimingSubmit.class));
    }

    @Test
    @DisplayName("设置：状态非进行中失败文案逐字")
    void 设置状态非进行中失败文案() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(3)));

        TimingSubmitResponse resp = service.setTimingSubmit(INST_ID, request());

        assertThat(resp.success()).isFalse();
        assertThat(resp.message()).isEqualTo("流程状态不是进行中，无法设置定时提交");
    }

    @Test
    @DisplayName("设置：过去时间失败文案逐字")
    void 设置过去时间失败文案() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        TimingSubmitRequest past = new TimingSubmitRequest(USER_ID, STEP_ID, TASK_ID,
                LocalDateTime.now().minusMinutes(1), "同意");

        TimingSubmitResponse resp = service.setTimingSubmit(INST_ID, past);

        assertThat(resp.success()).isFalse();
        assertThat(resp.message()).isEqualTo("定时提交时间必须是未来时间");
    }

    @Test
    @DisplayName("设置：已存在待执行定时提交失败文案逐字")
    void 设置已存在待执行失败文案() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        when(instTimingSubmitRepository.findByTaskId(STEP_ID)).thenReturn(submitPo(5L, 0));

        TimingSubmitResponse resp = service.setTimingSubmit(INST_ID, request());

        assertThat(resp.success()).isFalse();
        assertThat(resp.message()).isEqualTo("该任务已存在待执行的定时提交");
    }

    @Test
    @DisplayName("设置：已存在但非待执行不拦截（按 stepId 查重的既有口径）")
    void 设置已存在非待执行不拦截() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        when(instTimingSubmitRepository.findByTaskId(STEP_ID)).thenReturn(submitPo(5L, 2));
        when(instTimingSubmitRepository.insert(any(InstTimingSubmit.class))).thenAnswer(inv -> {
            InstTimingSubmit po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });

        TimingSubmitResponse resp = service.setTimingSubmit(INST_ID, request());

        assertThat(resp.success()).isTrue();
        assertThat(resp.data()).isEqualTo(99L);
    }

    @Test
    @DisplayName("设置：成功落库列集与操作日志 11 参原样、响应带格式化时间")
    void 设置成功落库列集与日志口径() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        when(instTimingSubmitRepository.findByTaskId(STEP_ID)).thenReturn(null);
        when(instTimingSubmitRepository.insert(any(InstTimingSubmit.class))).thenAnswer(inv -> {
            InstTimingSubmit po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });

        TimingSubmitResponse resp = service.setTimingSubmit(INST_ID, request());

        assertThat(resp.success()).isTrue();
        assertThat(resp.data()).isEqualTo(99L);
        assertThat(resp.message()).isEqualTo(FUTURE.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        ArgumentCaptor<InstTimingSubmit> captor = ArgumentCaptor.forClass(InstTimingSubmit.class);
        verify(instTimingSubmitRepository).insert(captor.capture());
        InstTimingSubmit saved = captor.getValue();
        assertThat(saved.getInstId()).isEqualTo(INST_ID);
        assertThat(saved.getProcId()).isEqualTo("proc-001");
        assertThat(saved.getStepId()).isEqualTo(STEP_ID);
        assertThat(saved.getTaskId()).isEqualTo(TASK_ID);
        assertThat(saved.getSubmitTime()).isEqualTo(FUTURE);
        assertThat(saved.getSubmitUser()).isEqualTo(USER_ID);
        assertThat(saved.getStatus()).isZero();
        assertThat(saved.getRemark()).isEqualTo("同意");
        assertThat(saved.getTenantId()).isEqualTo(7L);
        assertThat(saved.getCreateBy()).isEqualTo(USER_ID);
        assertThat(saved.getCreateTime()).isNotNull();
        assertThat(saved.getDelFlag()).isZero();

        String timeStr = FUTURE.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        // 存量 11 参错位口径原样锁定（addInstOperateLog 兼容重载，不修）
        verify(processOperateLogService).addInstOperateLog(
                eq(INST_ID), eq(STEP_ID), eq(TASK_ID),
                eq("SET_TIMING_SUBMIT"),
                eq(USER_ID), eq(USER_ID),
                eq("设置定时提交（" + timeStr + "）"),
                eq("同意"),
                isNull(), isNull(),
                eq("{\"submitTime\":\"" + timeStr + "\",\"opinion\":\"同意\"}"));
    }

    @Test
    @DisplayName("设置：opinion 为 null 时 extraData 空串兜底")
    void 设置意见为空extraData空串() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        when(instTimingSubmitRepository.insert(any(InstTimingSubmit.class))).thenAnswer(inv -> {
            InstTimingSubmit po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        TimingSubmitRequest noOpinion = new TimingSubmitRequest(USER_ID, STEP_ID, TASK_ID, FUTURE, null);

        TimingSubmitResponse resp = service.setTimingSubmit(INST_ID, noOpinion);

        assertThat(resp.success()).isTrue();
        String timeStr = FUTURE.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        verify(processOperateLogService).addInstOperateLog(
                eq(INST_ID), eq(STEP_ID), eq(TASK_ID),
                eq("SET_TIMING_SUBMIT"),
                eq(USER_ID), eq(USER_ID),
                eq("设置定时提交（" + timeStr + "）"),
                isNull(),
                isNull(), isNull(),
                eq("{\"submitTime\":\"" + timeStr + "\",\"opinion\":\"\"}"));
    }

    @Test
    @DisplayName("设置：操作日志写入失败吞掉不阻断定时提交")
    void 设置日志失败不阻断() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        when(instTimingSubmitRepository.insert(any(InstTimingSubmit.class))).thenAnswer(inv -> {
            InstTimingSubmit po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        doThrow(new RuntimeException("log down")).when(processOperateLogService).addInstOperateLog(
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString(),
                anyString(), any(), any(), any(), any());

        TimingSubmitResponse resp = service.setTimingSubmit(INST_ID, request());

        assertThat(resp.success()).isTrue();
        assertThat(resp.data()).isEqualTo(99L);
    }

    // ==================== cancelTimingSubmit ====================

    @Test
    @DisplayName("取消：写日志并按实例取消，响应已取消")
    void 取消写日志并取消() {
        when(instTimingSubmitRepository.cancelByInstId(INST_ID)).thenReturn(2);

        TimingSubmitResponse resp = service.cancelTimingSubmit(INST_ID, USER_ID);

        assertThat(resp.success()).isTrue();
        assertThat(resp.message()).isEqualTo("已取消");
        verify(processOperateLogService).addInstOperateLog(
                eq(INST_ID), isNull(), isNull(),
                eq("CANCEL_TIMING_SUBMIT"),
                eq(USER_ID), eq(USER_ID),
                eq("取消定时提交"),
                isNull(), isNull(), isNull(),
                eq("{}"));
        verify(instTimingSubmitRepository).cancelByInstId(INST_ID);
    }

    @Test
    @DisplayName("取消：日志失败不阻断取消")
    void 取消日志失败不阻断() {
        doThrow(new RuntimeException("log down")).when(processOperateLogService).addInstOperateLog(
                anyString(), any(), any(), anyString(), anyString(), anyString(),
                anyString(), any(), any(), any(), anyString());
        when(instTimingSubmitRepository.cancelByInstId(INST_ID)).thenReturn(0);

        TimingSubmitResponse resp = service.cancelTimingSubmit(INST_ID, USER_ID);

        assertThat(resp.success()).isTrue();
        verify(instTimingSubmitRepository).cancelByInstId(INST_ID);
    }

    @Test
    @DisplayName("按任务取消：记录不存在失败文案逐字")
    void 按任务取消记录不存在() {
        when(instTimingSubmitRepository.findByTaskId(TASK_ID)).thenReturn(null);

        TimingSubmitResponse resp = service.cancelTimingSubmitByTaskId(TASK_ID, USER_ID);

        assertThat(resp.success()).isFalse();
        assertThat(resp.message()).isEqualTo("定时提交记录不存在");
    }

    @Test
    @DisplayName("按任务取消：非待执行失败文案逐字")
    void 按任务取消非待执行() {
        when(instTimingSubmitRepository.findByTaskId(TASK_ID)).thenReturn(submitPo(5L, 1));

        TimingSubmitResponse resp = service.cancelTimingSubmitByTaskId(TASK_ID, USER_ID);

        assertThat(resp.success()).isFalse();
        assertThat(resp.message()).isEqualTo("只能取消待执行的定时提交");
        verify(instTimingSubmitRepository, never()).updateStatus(any(), any());
    }

    @Test
    @DisplayName("按任务取消：待执行更新状态为 2")
    void 按任务取消成功更新状态() {
        when(instTimingSubmitRepository.findByTaskId(TASK_ID)).thenReturn(submitPo(5L, 0));
        when(instTimingSubmitRepository.updateStatus(5L, 2)).thenReturn(1);

        TimingSubmitResponse resp = service.cancelTimingSubmitByTaskId(TASK_ID, USER_ID);

        assertThat(resp.success()).isTrue();
        assertThat(resp.message()).isEqualTo("已取消");
        verify(instTimingSubmitRepository).updateStatus(5L, 2);
    }

    // ==================== 状态查询 ====================

    @Test
    @DisplayName("状态：无记录返回 null（null 列表与空列表同口径）")
    void 状态无记录返回null() {
        when(instTimingSubmitRepository.findByInstId(INST_ID)).thenReturn(null);
        assertThat(service.getTimingSubmitStatus(INST_ID)).isNull();

        when(instTimingSubmitRepository.findByInstId(INST_ID)).thenReturn(List.of());
        assertThat(service.getTimingSubmitStatus(INST_ID)).isNull();
    }

    @Test
    @DisplayName("状态：取首条记录并映射全部 VO 字段与步骤名")
    void 状态字段映射与步骤名() {
        InstTimingSubmit po = submitPo(5L, 0);
        when(instTimingSubmitRepository.findByInstId(INST_ID)).thenReturn(List.of(po));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        InstStep step = new InstStep();
        step.setStepName("部门审批");
        when(instStepQueryRepository.findOneByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(step);

        TimingSubmitStatusVO vo = service.getTimingSubmitStatus(INST_ID);

        assertThat(vo).isNotNull();
        assertThat(vo.id()).isEqualTo(5L);
        assertThat(vo.instanceId()).isEqualTo(INST_ID);
        assertThat(vo.taskId()).isEqualTo(TASK_ID);
        assertThat(vo.stepId()).isEqualTo(STEP_ID);
        assertThat(vo.stepName()).isEqualTo("部门审批");
        assertThat(vo.submitTime()).isEqualTo(FUTURE);
        assertThat(vo.status()).isEqualTo("pending");
        assertThat(vo.remark()).isEqualTo("同意");
        assertThat(vo.submitType()).isEqualTo(1);
        assertThat(vo.createTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0));
        assertThat(vo.executeTime()).isNull();
        assertThat(vo.errorMsg()).isNull();
    }

    @Test
    @DisplayName("状态：步骤行缺失/步骤ID为空/实例为空时步骤名为 null")
    void 状态步骤名兜底为null() {
        InstTimingSubmit po = submitPo(5L, 1);
        when(instTimingSubmitRepository.findByInstId(INST_ID)).thenReturn(List.of(po));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        when(instStepQueryRepository.findOneByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(null);
        assertThat(service.getTimingSubmitStatus(INST_ID).stepName()).isNull();
        assertThat(service.getTimingSubmitStatus(INST_ID).status()).isEqualTo("executed");

        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());
        assertThat(service.getTimingSubmitStatus(INST_ID).stepName()).isNull();

        InstTimingSubmit noStep = submitPo(6L, 2);
        noStep.setStepId(null);
        when(instTimingSubmitRepository.findByInstId(INST_ID)).thenReturn(List.of(noStep));
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        assertThat(service.getTimingSubmitStatus(INST_ID).stepName()).isNull();
        assertThat(service.getTimingSubmitStatus(INST_ID).status()).isEqualTo("cancelled");
    }

    @Test
    @DisplayName("按任务查状态：不存在返回 null")
    void 按任务查状态不存在() {
        when(instTimingSubmitRepository.findByTaskId(TASK_ID)).thenReturn(null);
        assertThat(service.getTimingSubmitStatusByTaskId(TASK_ID)).isNull();
    }

    @Test
    @DisplayName("按任务查状态：字段映射与未知状态文本")
    void 按任务查状态字段映射() {
        InstTimingSubmit po = submitPo(5L, 9);
        when(instTimingSubmitRepository.findByTaskId(TASK_ID)).thenReturn(po);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(2)));
        InstStep step = new InstStep();
        step.setStepName("部门审批");
        when(instStepQueryRepository.findOneByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(step);

        TimingSubmitStatusVO vo = service.getTimingSubmitStatusByTaskId(TASK_ID);

        assertThat(vo.id()).isEqualTo(5L);
        assertThat(vo.instanceId()).isEqualTo(INST_ID);
        assertThat(vo.stepName()).isEqualTo("部门审批");
        assertThat(vo.status()).isEqualTo("unknown");
        assertThat(vo.submitType()).isEqualTo(1);
    }

    // ==================== 我的列表 ====================

    @Test
    @DisplayName("我的列表：分页偏移计算与 VO 映射（状态空兜底 pending、时间空兜底 null）")
    void 我的列表分页与映射() {
        TimingSubmitMyListRow po = new TimingSubmitMyListRow(INST_ID, "请假申请", FUTURE, 1,
                LocalDateTime.of(2026, 12, 1, 9, 0));
        TimingSubmitMyListRow bare = new TimingSubmitMyListRow("inst-002", null, null, null, null);
        when(timingSubmitMyListRepository.listMyTimingSubmit(USER_ID, 10, 20)).thenReturn(List.of(po, bare));
        when(timingSubmitMyListRepository.countMyTimingSubmit(USER_ID)).thenReturn(42L);

        TimingSubmitPageVO page = service.getMyTimingSubmitList(USER_ID, 3, 10);

        assertThat(page.total()).isEqualTo(42L);
        assertThat(page.pageNum()).isEqualTo(3);
        assertThat(page.pageSize()).isEqualTo(10);
        assertThat(page.list()).hasSize(2);
        TimingSubmitMyListVO first = page.list().get(0);
        assertThat(first.instanceId()).isEqualTo(INST_ID);
        assertThat(first.instanceName()).isEqualTo("请假申请");
        assertThat(first.submitTime()).isEqualTo(FUTURE.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        assertThat(first.status()).isEqualTo("executed");
        assertThat(first.createTime()).isEqualTo("2026-12-01 09:00:00");
        TimingSubmitMyListVO second = page.list().get(1);
        assertThat(second.instanceName()).isNull();
        assertThat(second.submitTime()).isNull();
        assertThat(second.status()).isEqualTo("pending");
        assertThat(second.createTime()).isNull();
    }

    // ==================== 执行提交 ====================

    @Test
    @DisplayName("执行：任务不存在异常文案逐字")
    void 执行任务不存在异常文案() {
        when(flowableEngineGateway.findTaskById(TASK_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.executeSubmitByTaskId(TASK_ID, USER_ID, "同意", null))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务已不存在: " + TASK_ID);
        verify(flowableEngineGateway, never()).completeTask(anyString(), any());
    }

    @Test
    @DisplayName("执行：变量为 null 时兜底空 Map 并写入 opinion/timingSubmit")
    void 执行默认变量() {
        EngineTask task = new EngineTask(TASK_ID, null, null, null, null, null);
        when(flowableEngineGateway.findTaskById(TASK_ID)).thenReturn(task);

        service.executeSubmitByTaskId(TASK_ID, USER_ID, "同意", null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(flowableEngineGateway).completeTask(eq(TASK_ID), captor.capture());
        assertThat(captor.getValue()).containsEntry("opinion", "同意").containsEntry("timingSubmit", true);
    }

    @Test
    @DisplayName("执行：既有变量保留并追加 opinion/timingSubmit")
    void 执行既有变量保留() {
        EngineTask task = new EngineTask(TASK_ID, null, null, null, null, null);
        when(flowableEngineGateway.findTaskById(TASK_ID)).thenReturn(task);
        Map<String, Object> vars = new HashMap<>();
        vars.put("days", 3);

        service.executeSubmitByTaskId(TASK_ID, USER_ID, "同意", vars);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(flowableEngineGateway).completeTask(eq(TASK_ID), captor.capture());
        assertThat(captor.getValue()).containsEntry("days", 3)
                .containsEntry("opinion", "同意").containsEntry("timingSubmit", true);
    }
}