package org.flowengine.workflow.application.workflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.domain.idempotent.CommandIdempotencyService;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepApproverResolver;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * T-01 领域第三道闸：{@link TaskExecutionService.SystemApprovalBypass} 仅在网关复核通过后
 * 由 OaActionGatewayImpl 设置；绑定 taskId 的令牌放行办理人强校验并以系统账号 0 办理，
 * 无令牌/他任务令牌时普通用户强校验行为不变。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("TaskExecutionService 系统直通旁路（T-01）")
@Tag("dev")
@Tag("local")
class TaskExecutionServiceSystemBypassTest {

    private static final String TASK_ID = "task-1";

    @Mock private FlowMetrics flowMetrics;
    @Mock private FlowableEngineGateway flowableEngineGateway;
    @Mock private CommandIdempotencyService idempotentService;
    @Mock private InstInfoRepository instInfoRepository;
    @Mock private StepInstanceRepository stepInstanceRepository;
    @Mock private InstStepQueryRepository instStepQueryRepository;
    @Mock private OpinionRepository opinionRepository;
    @Mock private ProcessOperateLogRepository processOperateLogRepository;
    @Mock private WorkflowStatsCounterService statsCounterService;
    @Mock private StepSignUserRepository stepSignUserRepository;
    @Mock private SubmitPostProcessService submitPostProcessService;
    @Mock private SubmitSnapshotService submitSnapshotService;
    @Mock private TraceContext traceContext;
    @Mock private TaskSupportService taskSupportService;
    @Mock private CollaborationGateService collaborationGateService;
    @Mock private AutomationRouteService automationRouteService;
    @Mock private StepApproverResolver stepApproverResolver;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private TaskExecutionService service;

    @AfterEach
    void clearBypass() {
        TaskExecutionService.SystemApprovalBypass.clear();
    }

    private void stubTaskExistsAndUnauthorized() {
        lenient().when(instInfoRepository.findNotDeletedByTaskId(anyString())).thenReturn(Optional.empty());
        lenient().when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(null);
        lenient().when(taskSupportService.resolveLoginUserId()).thenReturn(null);
        lenient().when(taskSupportService.resolveRealTaskId(TASK_ID, "0")).thenReturn(TASK_ID);
        lenient().when(taskSupportService.resolveRealTaskId(TASK_ID, "1001")).thenReturn(TASK_ID);
        lenient().when(flowableEngineGateway.findTaskById(TASK_ID))
                .thenReturn(new EngineTask(TASK_ID, "step-1", "100", null, null, null));
        // 关键：办理人校验明确返回 false；旁路生效时必须跳过它
        lenient().when(taskSupportService.isAuthorizedTaskHandler(anyString(), anyString(), any()))
                .thenReturn(false);
    }

    private TaskActionDTO dto(String userId) {
        TaskActionDTO dto = new TaskActionDTO();
        dto.setTaskId(TASK_ID);
        dto.setUserId(userId);
        dto.setActionType("next");
        dto.setOpinion("系统自动审批：策略 smart-route-v1 / 记录 R1");
        return dto;
    }

    @Test
    @DisplayName("旁路令牌匹配本任务：跳过办理人校验，以 0 账号推进引擎")
    void bypassTokenSkipsHandlerCheckAndForcesSystemUser() {
        stubTaskExistsAndUnauthorized();
        TaskExecutionService.SystemApprovalBypass.open(
                new TaskExecutionService.SystemApprovalBypass.Token(0L, TASK_ID, "R1", "N1"));

        TaskActionDTO dto = dto("1001"); // 模拟 HTTP 会话管理员，不得覆盖系统身份
        service.completeTask(TASK_ID, dto);

        assertEquals("0", dto.getUserId());
        verify(flowableEngineGateway).completeTask(eq(TASK_ID), any());
        verify(taskSupportService, never())
                .isAuthorizedTaskHandler(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("无令牌：非办理人仍被强校验拒绝，引擎不推进")
    void withoutTokenUnauthorizedStillRejected() {
        stubTaskExistsAndUnauthorized();

        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> service.completeTask(TASK_ID, dto("1001")));
        assertTrue(ex.getMessage().contains("无权提交该任务"), ex.getMessage());
        verify(flowableEngineGateway, never()).completeTask(anyString(), any());
    }

    @Test
    @DisplayName("他任务令牌不得旁路本任务")
    void tokenBoundToOtherTaskDoesNotBypass() {
        stubTaskExistsAndUnauthorized();
        TaskExecutionService.SystemApprovalBypass.open(
                new TaskExecutionService.SystemApprovalBypass.Token(0L, "other-task", "R2", "N2"));

        assertThrows(WorkflowBusinessException.class,
                () -> service.completeTask(TASK_ID, dto("1001")));
        verify(flowableEngineGateway, never()).completeTask(anyString(), any());
    }
}
