package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.TimingSubmitDTO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.TimingSubmit;
import org.flowengine.workflow.domain.model.opinion.TimingSubmitOpinion;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.TimingSubmitRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * TimingSubmitApplicationService 行为锁定（AD-002 第十批端口化先行）。
 *
 * <p>钉死迁移前行为：保存校验顺序与文案、UUID 主键/缺省字段集、CAS 抢占分支、
 * 重试（+1 分钟推后）与超限失败、saveOpinion 的 opinionTypeStr→integer 映射
 * （pass/未知/null 均落 0）与 opinionId 不设置口径、取消三重校验文案、
 * 统计 Wrapper 口径、分页 offset 计算。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TimingSubmitApplicationService 行为锁定（第十批）")
@Tag("dev")
class TimingSubmitApplicationServiceBehaviorLockTest {

    @Mock
    private TimingSubmitRepository timingSubmitRepository;

    @Mock
    private FlowableEngineGateway flowableEngineGateway;

    @Mock
    private SendMsgApplicationService sendMsgApplicationService;

    @Mock
    private OpinionRepository opinionRepository;

    @InjectMocks
    private TimingSubmitApplicationService service;

    private static TimingSubmit pendingRecord(String id) {
        TimingSubmit po = new TimingSubmit();
        po.setId(id);
        po.setTaskId("TASK-1");
        po.setInstId("INST-1");
        po.setStepId("STEP-1");
        po.setProcId("PROC-1");
        po.setUserId("1001");
        po.setLoginName("zhangsan");
        po.setOpinion("同意");
        po.setResult("reject");
        po.setStatus(TimingSubmitApplicationService.STATUS_PENDING);
        po.setSubmitTime(LocalDateTime.now().minusMinutes(1));
        po.setRetryCount(0);
        po.setDelFlag(0);
        return po;
    }

    private static EngineTask engineTask() {
        return new EngineTask("TASK-1", "STEP-1", null, null, "INST-1", "PROC-1");
    }

    private static TimingSubmitDTO dto() {
        TimingSubmitDTO dto = new TimingSubmitDTO();
        dto.setTaskId("TASK-1");
        dto.setUserId("1001");
        dto.setLoginName("zhangsan");
        dto.setOpinion("同意");
        dto.setResult("reject");
        dto.setSubmitTime(LocalDateTime.of(2026, 12, 13, 9, 0));
        dto.setTenantId("T-1");
        return dto;
    }

    // ==================== init ====================

    @Test
    @DisplayName("初始化：executing 遗留任务重置 pending 并刷新 updateTime，其余字段不动")
    void 初始化重置遗留任务() {
        TimingSubmit executing = pendingRecord("TS-1");
        executing.setStatus(TimingSubmitApplicationService.STATUS_EXECUTING);
        when(timingSubmitRepository.findExecuting()).thenReturn(List.of(executing));

        service.init();

        // Wrapper 口径（status=executing + del_flag=0）下沉适配器，由适配器契约测试钉死
        verify(timingSubmitRepository).findExecuting();
        ArgumentCaptor<TimingSubmit> captor = ArgumentCaptor.forClass(TimingSubmit.class);
        verify(timingSubmitRepository).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(TimingSubmitApplicationService.STATUS_PENDING);
        assertThat(captor.getValue().getUpdateTime()).isNotNull();
        assertThat(captor.getValue().getTaskId()).isEqualTo("TASK-1");
    }

    @Test
    @DisplayName("初始化：查询异常吞掉只记日志，不阻断启动")
    void 初始化异常吞掉() {
        when(timingSubmitRepository.findExecuting())
                .thenThrow(new RuntimeException("table missing"));

        service.init();

        verify(timingSubmitRepository, never()).updateById(any(TimingSubmit.class));
    }

    // ==================== saveTimingSubmit ====================

    @Test
    @DisplayName("保存：任务不存在返回失败，文案逐字，不落库")
    void 保存任务不存在() {
        when(flowableEngineGateway.findTaskById("TASK-1")).thenReturn(null);

        TimingSubmitApplicationService.TimingSubmitResult result = service.saveTimingSubmit(dto());

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).isEqualTo("任务不存在: TASK-1");
        verify(timingSubmitRepository, never()).insert(any(TimingSubmit.class));
    }

    @Test
    @DisplayName("保存：已存在待执行记录返回失败，文案逐字，不落库")
    void 保存重复待执行() {
        EngineTask task = engineTask();
        when(flowableEngineGateway.findTaskById("TASK-1")).thenReturn(task);
        when(timingSubmitRepository.countPendingByTaskIdAndLoginName("TASK-1", "zhangsan")).thenReturn(1);

        TimingSubmitApplicationService.TimingSubmitResult result = service.saveTimingSubmit(dto());

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).isEqualTo("该任务已存在待执行的定时提交");
        verify(timingSubmitRepository, never()).insert(any(TimingSubmit.class));
    }

    @Test
    @DisplayName("保存：UUID 主键 + 全字段集 + pending/retry0/delFlag0 缺省，成功文案逐字")
    void 保存成功字段集() {
        EngineTask task = engineTask();
        when(flowableEngineGateway.findTaskById("TASK-1")).thenReturn(task);
        when(timingSubmitRepository.countPendingByTaskIdAndLoginName("TASK-1", "zhangsan")).thenReturn(0);

        TimingSubmitApplicationService.TimingSubmitResult result = service.saveTimingSubmit(dto());

        ArgumentCaptor<TimingSubmit> captor = ArgumentCaptor.forClass(TimingSubmit.class);
        verify(timingSubmitRepository).insert(captor.capture());
        TimingSubmit po = captor.getValue();
        assertThat(po.getId()).hasSize(32).doesNotContain("-");
        assertThat(po.getTaskId()).isEqualTo("TASK-1");
        assertThat(po.getInstId()).isEqualTo("INST-1");
        assertThat(po.getStepId()).isEqualTo("STEP-1");
        assertThat(po.getProcId()).isEqualTo("PROC-1");
        assertThat(po.getUserId()).isEqualTo("1001");
        assertThat(po.getLoginName()).isEqualTo("zhangsan");
        assertThat(po.getOpinion()).isEqualTo("同意");
        assertThat(po.getResult()).isEqualTo("reject");
        assertThat(po.getSubmitTime()).isEqualTo(LocalDateTime.of(2026, 12, 13, 9, 0));
        assertThat(po.getStatus()).isEqualTo(TimingSubmitApplicationService.STATUS_PENDING);
        assertThat(po.getRetryCount()).isZero();
        assertThat(po.getCreateTime()).isNotNull();
        assertThat(po.getUpdateTime()).isNotNull();
        assertThat(po.getDelFlag()).isZero();
        assertThat(po.getTenantId()).isEqualTo("T-1");
        assertThat(po.getExecuteTime()).isNull();
        assertThat(po.getFailReason()).isNull();

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getId()).isEqualTo(po.getId());
        assertThat(result.getMessage()).isEqualTo("定时提交保存成功，将在 " + dto().getSubmitTime() + " 执行");
    }

    // ==================== executeTimingSubmit ====================

    @Test
    @DisplayName("执行：记录不存在返回 NOT_FOUND，不抢占")
    void 执行记录不存在() {
        when(timingSubmitRepository.findById("TS-NONE")).thenReturn(null);

        assertThat(service.executeTimingSubmit("TS-NONE"))
                .isEqualTo(TimingSubmitApplicationService.ExecuteOutcome.NOT_FOUND);
        verify(timingSubmitRepository, never()).casPendingToExecuting(anyString(), any());
    }

    @Test
    @DisplayName("执行：CAS 未抢到返回 SKIPPED，不写意见不推进流程不回写")
    void 执行CAS未抢到() {
        when(timingSubmitRepository.findById("TS-1")).thenReturn(pendingRecord("TS-1"));
        when(timingSubmitRepository.casPendingToExecuting(eq("TS-1"), any(LocalDateTime.class))).thenReturn(0);

        assertThat(service.executeTimingSubmit("TS-1"))
                .isEqualTo(TimingSubmitApplicationService.ExecuteOutcome.SKIPPED);
        verifyNoInteractions(opinionRepository, sendMsgApplicationService);
        verify(flowableEngineGateway, never()).completeTask(anyString(), any());
        verify(timingSubmitRepository, never()).updateById(any(TimingSubmit.class));
    }

    @Test
    @DisplayName("执行：成功路径——意见/变量/通知/回写字段集逐字，返回 EXECUTED")
    @SuppressWarnings("unchecked")
    void 执行成功路径() {
        TimingSubmit record = pendingRecord("TS-1");
        EngineTask task = engineTask();
        when(timingSubmitRepository.findById("TS-1")).thenReturn(record);
        when(timingSubmitRepository.casPendingToExecuting(eq("TS-1"), any(LocalDateTime.class))).thenReturn(1);
        when(flowableEngineGateway.findTaskById("TASK-1")).thenReturn(task);

        assertThat(service.executeTimingSubmit("TS-1"))
                .isEqualTo(TimingSubmitApplicationService.ExecuteOutcome.EXECUTED);

        ArgumentCaptor<TimingSubmitOpinion> opinionCaptor = ArgumentCaptor.forClass(TimingSubmitOpinion.class);
        verify(opinionRepository).insertForTimingSubmit(opinionCaptor.capture());
        TimingSubmitOpinion opinion = opinionCaptor.getValue();
        assertThat(opinion.instId()).isEqualTo("INST-1");
        assertThat(opinion.stepId()).isEqualTo("STEP-1");
        assertThat(opinion.userId()).isEqualTo("1001");
        assertThat(opinion.content()).isEqualTo("同意");
        // 类型代码原样透传（reject→4 的 PO setter 转换由适配器契约测试钉死）
        assertThat(opinion.opinionTypeCode()).isEqualTo("reject");
        assertThat(opinion.createTime()).isNotNull();
        // 投影只有六组件：opinionId/loginName 等其余列结构性不参与插入（适配器契约测试钉死 PO 侧 null）

        ArgumentCaptor<Map<String, Object>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(flowableEngineGateway).completeTask(eq("TASK-1"), varsCaptor.capture());
        assertThat(varsCaptor.getValue())
                .containsEntry("opinion", "同意")
                .containsEntry("approvalResult", "reject")
                .containsEntry("timingSubmit", true)
                .containsEntry("timingSubmitId", "TS-1");

        verify(sendMsgApplicationService).sendTodoMsg("INST-1", "STEP-1", null, "定时提交已完成");

        ArgumentCaptor<TimingSubmit> updateCaptor = ArgumentCaptor.forClass(TimingSubmit.class);
        verify(timingSubmitRepository).updateById(updateCaptor.capture());
        assertThat(updateCaptor.getValue().getStatus()).isEqualTo(TimingSubmitApplicationService.STATUS_COMPLETED);
        assertThat(updateCaptor.getValue().getExecuteTime()).isNotNull();
        assertThat(updateCaptor.getValue().getUpdateTime()).isNotNull();
    }

    @Test
    @DisplayName("执行：任务已不存在——重试次数+1、状态回 pending、submitTime 推后 1 分钟，返回 FAILED")
    void 执行失败重试() {
        TimingSubmit record = pendingRecord("TS-1");
        when(timingSubmitRepository.findById("TS-1")).thenReturn(record);
        when(timingSubmitRepository.casPendingToExecuting(eq("TS-1"), any(LocalDateTime.class))).thenReturn(1);
        when(flowableEngineGateway.findTaskById("TASK-1")).thenReturn(null);

        LocalDateTime before = LocalDateTime.now();
        assertThat(service.executeTimingSubmit("TS-1"))
                .isEqualTo(TimingSubmitApplicationService.ExecuteOutcome.FAILED);

        ArgumentCaptor<TimingSubmit> captor = ArgumentCaptor.forClass(TimingSubmit.class);
        verify(timingSubmitRepository).updateById(captor.capture());
        TimingSubmit updated = captor.getValue();
        assertThat(updated.getRetryCount()).isEqualTo(1);
        assertThat(updated.getStatus()).isEqualTo(TimingSubmitApplicationService.STATUS_PENDING);
        assertThat(updated.getSubmitTime()).isAfter(before.plusSeconds(50)).isBefore(before.plusSeconds(70));
        assertThat(updated.getFailReason()).isNull();
        verifyNoInteractions(opinionRepository);
        verify(flowableEngineGateway, never()).completeTask(anyString(), any());
    }

    @Test
    @DisplayName("执行：重试次数为 null 按 0 处理，仍走重试分支")
    void 执行失败重试次数null() {
        TimingSubmit record = pendingRecord("TS-1");
        record.setRetryCount(null);
        when(timingSubmitRepository.findById("TS-1")).thenReturn(record);
        when(timingSubmitRepository.casPendingToExecuting(eq("TS-1"), any(LocalDateTime.class))).thenReturn(1);
        when(flowableEngineGateway.findTaskById("TASK-1")).thenReturn(null);

        assertThat(service.executeTimingSubmit("TS-1"))
                .isEqualTo(TimingSubmitApplicationService.ExecuteOutcome.FAILED);

        ArgumentCaptor<TimingSubmit> captor = ArgumentCaptor.forClass(TimingSubmit.class);
        verify(timingSubmitRepository).updateById(captor.capture());
        assertThat(captor.getValue().getRetryCount()).isEqualTo(1);
        assertThat(captor.getValue().getStatus()).isEqualTo(TimingSubmitApplicationService.STATUS_PENDING);
    }

    @Test
    @DisplayName("执行：达到最大重试次数置 failed 并记录 failReason（异常 message 逐字）")
    void 执行失败超限() {
        TimingSubmit record = pendingRecord("TS-1");
        record.setRetryCount(3);
        LocalDateTime originalSubmitTime = record.getSubmitTime();
        when(timingSubmitRepository.findById("TS-1")).thenReturn(record);
        when(timingSubmitRepository.casPendingToExecuting(eq("TS-1"), any(LocalDateTime.class))).thenReturn(1);
        when(flowableEngineGateway.findTaskById("TASK-1")).thenReturn(null);

        assertThat(service.executeTimingSubmit("TS-1"))
                .isEqualTo(TimingSubmitApplicationService.ExecuteOutcome.FAILED);

        ArgumentCaptor<TimingSubmit> captor = ArgumentCaptor.forClass(TimingSubmit.class);
        verify(timingSubmitRepository).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(TimingSubmitApplicationService.STATUS_FAILED);
        assertThat(captor.getValue().getFailReason()).isEqualTo("任务已不存在: TASK-1");
        assertThat(captor.getValue().getSubmitTime()).isEqualTo(originalSubmitTime);
        assertThat(captor.getValue().getRetryCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("执行：saveOpinion 类型代码原样透传——pass/未知代码/null 不在应用层加工（PO 侧落 0 由适配器钉死）")
    void 执行意见类型映射口径() {
        for (String result : new String[]{"pass", "weird", null}) {
            org.mockito.Mockito.reset(opinionRepository, flowableEngineGateway, timingSubmitRepository, sendMsgApplicationService);
            TimingSubmit record = pendingRecord("TS-1");
            record.setResult(result);
            EngineTask task = engineTask();
            when(timingSubmitRepository.findById("TS-1")).thenReturn(record);
            when(timingSubmitRepository.casPendingToExecuting(eq("TS-1"), any(LocalDateTime.class))).thenReturn(1);
            when(flowableEngineGateway.findTaskById("TASK-1")).thenReturn(task);

            service.executeTimingSubmit("TS-1");

            ArgumentCaptor<TimingSubmitOpinion> captor = ArgumentCaptor.forClass(TimingSubmitOpinion.class);
            verify(opinionRepository).insertForTimingSubmit(captor.capture());
            assertThat(captor.getValue().opinionTypeCode())
                    .as("result=%s 应原样透传给端口", result)
                    .isEqualTo(result);
        }
    }

    // ==================== 查询/统计 ====================

    @Test
    @DisplayName("用户记录查询：offset=(page-1)*size，limit/offset 参数位保持")
    void 用户记录分页参数() {
        when(timingSubmitRepository.findByUserId("1001", "pending", 10, 20)).thenReturn(List.of());

        service.getUserTimingSubmits("1001", "pending", 3, 10);

        verify(timingSubmitRepository).findByUserId("1001", "pending", 10, 20);
    }

    @Test
    @DisplayName("任务记录查询与待执行计数：原样透传")
    void 任务查询与计数透传() {
        when(timingSubmitRepository.findByTaskIdAndLoginName("TASK-1", "zhangsan")).thenReturn(List.of());
        when(timingSubmitRepository.countPendingByTaskIdAndLoginName("TASK-1", "zhangsan")).thenReturn(2);

        assertThat(service.getTaskTimingSubmits("TASK-1", "zhangsan")).isEmpty();
        assertThat(service.countPendingTimingSubmits("TASK-1", "zhangsan")).isEqualTo(2);
    }

    @Test
    @DisplayName("统计：三次计数按 pending/executing/failed 顺序（Wrapper delFlag=0 口径由适配器钉死）")
    void 统计三态计数() {
        when(timingSubmitRepository.countByStatus(anyString())).thenReturn(2L, 3L, 4L);

        TimingSubmitApplicationService.TimingSubmitStatistics stats = service.getStatistics();

        assertThat(stats.getPendingCount()).isEqualTo(2L);
        assertThat(stats.getExecutingCount()).isEqualTo(3L);
        assertThat(stats.getFailedCount()).isEqualTo(4L);
        assertThat(stats.getTotalExecuted()).isZero();

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(timingSubmitRepository);
        order.verify(timingSubmitRepository).countByStatus(TimingSubmitApplicationService.STATUS_PENDING);
        order.verify(timingSubmitRepository).countByStatus(TimingSubmitApplicationService.STATUS_EXECUTING);
        order.verify(timingSubmitRepository).countByStatus(TimingSubmitApplicationService.STATUS_FAILED);
        order.verifyNoMoreInteractions();
    }

    // ==================== 取消 ====================

    @Test
    @DisplayName("取消：记录不存在返回 false")
    void 取消记录不存在() {
        when(timingSubmitRepository.findById("TS-NONE")).thenReturn(null);

        assertThat(service.cancelTimingSubmit("TS-NONE", "1001")).isFalse();
    }

    @Test
    @DisplayName("取消：非本人抛异常，文案逐字，先于状态校验")
    void 取消非本人抛异常() {
        TimingSubmit record = pendingRecord("TS-1");
        record.setStatus(TimingSubmitApplicationService.STATUS_EXECUTING);
        when(timingSubmitRepository.findById("TS-1")).thenReturn(record);

        assertThatThrownBy(() -> service.cancelTimingSubmit("TS-1", "9999"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("无权取消此定时提交");
        verify(timingSubmitRepository, never()).updateById(any(TimingSubmit.class));
    }

    @Test
    @DisplayName("取消：非 pending 抛异常，文案逐字")
    void 取消非待执行抛异常() {
        TimingSubmit record = pendingRecord("TS-1");
        record.setStatus(TimingSubmitApplicationService.STATUS_COMPLETED);
        when(timingSubmitRepository.findById("TS-1")).thenReturn(record);

        assertThatThrownBy(() -> service.cancelTimingSubmit("TS-1", "1001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("只能取消待执行的定时提交");
    }

    @Test
    @DisplayName("取消：成功置 cancelled 并刷新 updateTime，返回 true")
    void 取消成功() {
        when(timingSubmitRepository.findById("TS-1")).thenReturn(pendingRecord("TS-1"));

        assertThat(service.cancelTimingSubmit("TS-1", "1001")).isTrue();

        ArgumentCaptor<TimingSubmit> captor = ArgumentCaptor.forClass(TimingSubmit.class);
        verify(timingSubmitRepository).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(TimingSubmitApplicationService.STATUS_CANCELLED);
        assertThat(captor.getValue().getUpdateTime()).isNotNull();
    }

    @Test
    @DisplayName("批量取消：四条件查询口径（Wrapper 由适配器钉死），逐条走取消校验并计数")
    void 批量取消逐条计数() {
        TimingSubmit r1 = pendingRecord("TS-1");
        TimingSubmit r2 = pendingRecord("TS-2");
        when(timingSubmitRepository.findPendingByUserIdAndTaskId("1001", "TASK-1")).thenReturn(List.of(r1, r2));
        when(timingSubmitRepository.findById("TS-1")).thenReturn(r1);
        when(timingSubmitRepository.findById("TS-2")).thenReturn(r2);

        assertThat(service.cancelAllUserTimingSubmits("1001", "TASK-1")).isEqualTo(2);

        verify(timingSubmitRepository).findPendingByUserIdAndTaskId("1001", "TASK-1");
        verify(timingSubmitRepository, times(2)).updateById(any(TimingSubmit.class));
    }

    @Test
    @DisplayName("批量取消：单条校验异常原样上抛，不吞不继续")
    void 批量取消异常上抛() {
        TimingSubmit r1 = pendingRecord("TS-1");
        r1.setUserId("9999");
        when(timingSubmitRepository.findPendingByUserIdAndTaskId("1001", "TASK-1")).thenReturn(List.of(r1));
        when(timingSubmitRepository.findById("TS-1")).thenReturn(r1);

        assertThatThrownBy(() -> service.cancelAllUserTimingSubmits("1001", "TASK-1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("无权取消此定时提交");
    }
}