package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.domain.idempotent.CommandIdempotencyService;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.workflow.application.workflow.request.task.TaskBackRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskRejectRequest;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepApproverResolver;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link TaskExecutionService} 驳回/退回三处调用点的引擎实参顺序行为锁定。
 *
 * <p>存量缺陷：引擎签名 rejectTask(taskId, reason, targetStepId)，但
 * rejectTaskToStep / handleBackTask / handleRejectTask 历史上把目标步骤与意见传反，
 * 致 __reject_reason 落成步骤、__reject_target_step 落成意见，回退目标错乱。
 * 修正后三处均按 (taskId, 意见/reason, 目标步骤) 下发。本测试钉死该顺序，
 * 并锁定无目标步骤时走 rejectToPreviousStep(taskId, reason) 的兜底分支。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("TaskExecutionService 驳回实参顺序（reason 在前、目标步骤在后）")
@Tag("dev")
class TaskExecutionServiceRejectArgOrderTest {

    private static final String TASK_ID = "task-1";
    private static final String USER_ID = "1001";

    @Mock
    private FlowMetrics flowMetrics;
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private CommandIdempotencyService idempotentService;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private StepInstanceRepository stepInstanceRepository;
    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Mock
    private OpinionMapper opinionMapper;
    @Mock
    private ProcessOperateLogRepository processOperateLogRepository;
    @Mock
    private WorkflowStatsCounterService statsCounterService;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private SubmitPostProcessService submitPostProcessService;
    @Mock
    private SubmitSnapshotService submitSnapshotService;
    @Mock
    private TraceContext traceContext;
    @Mock
    private TaskSupportService taskSupportService;
    @Mock
    private CollaborationGateService collaborationGateService;
    @Mock
    private AutomationRouteService automationRouteService;
    @Mock
    private StepApproverResolver stepApproverResolver;
    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private TaskExecutionService service;

    private static StepSignUser task() {
        StepSignUser task = new StepSignUser();
        task.setInstid("inst-1");
        task.setStepid("step-1");
        task.setUserId(USER_ID);
        task.setProcKey("pk");
        task.setTaskId(TASK_ID);
        return task;
    }

    private void stubAuthorized() {
        lenient().when(instInfoRepository.findNotDeletedByTaskId(anyString())).thenReturn(Optional.empty());
        lenient().when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(task());
        lenient().when(taskSupportService.resolveRealTaskId(TASK_ID, USER_ID)).thenReturn(TASK_ID);
        lenient().when(flowableEngineGateway.findTaskById(TASK_ID))
                .thenReturn(new EngineTask(TASK_ID, "step-1", USER_ID, null, null, null));
        lenient().when(taskSupportService.isAuthorizedTaskHandler(TASK_ID, USER_ID, USER_ID)).thenReturn(true);
    }

    @Test
    @DisplayName("rejectTaskToStep：引擎收到 (taskId, opinion, targetStepId)，意见在前步骤在后")
    void 驳回到指定步骤实参顺序() {
        stubAuthorized();

        service.rejectTaskToStep(TASK_ID, "step-0", "驳回意见", USER_ID);

        verify(flowableEngineGateway).rejectTask(TASK_ID, "驳回意见", "step-0");
    }

    @Test
    @DisplayName("handleBackTask：有目标步骤时引擎收到 (taskId, reason, targetStepKey)")
    void 退回有目标步骤实参顺序() {
        stubAuthorized();
        TaskBackRequest request = new TaskBackRequest();
        request.setTargetStepKey("step-0");
        request.setReason("退回原因");

        service.handleBackTask(TASK_ID, request);

        verify(flowableEngineGateway).rejectTask(TASK_ID, "退回原因", "step-0");
    }

    @Test
    @DisplayName("handleBackTask：无目标步骤时走 rejectToPreviousStep(taskId, reason)")
    void 退回无目标步骤走上一步() {
        stubAuthorized();
        TaskBackRequest request = new TaskBackRequest();
        request.setReason("退回原因");

        service.handleBackTask(TASK_ID, request);

        verify(flowableEngineGateway).rejectToPreviousStep(TASK_ID, "退回原因");
    }

    @Test
    @DisplayName("handleRejectTask：有目标步骤时引擎收到 (taskId, opinion, targetStepId)")
    void 驳回有目标步骤实参顺序() {
        stubAuthorized();
        TaskRejectRequest request = new TaskRejectRequest();
        request.setTargetStepId("step-0");
        request.setOpinion("不同意");

        service.handleRejectTask(TASK_ID, request);

        verify(flowableEngineGateway).rejectTask(TASK_ID, "不同意", "step-0");
    }

    @Test
    @DisplayName("handleRejectTask：无目标步骤时走 rejectToPreviousStep(taskId, opinion)")
    void 驳回无目标步骤走上一步() {
        stubAuthorized();
        TaskRejectRequest request = new TaskRejectRequest();
        request.setOpinion("不同意");

        service.handleRejectTask(TASK_ID, request);

        verify(flowableEngineGateway).rejectToPreviousStep(TASK_ID, "不同意");
    }
}