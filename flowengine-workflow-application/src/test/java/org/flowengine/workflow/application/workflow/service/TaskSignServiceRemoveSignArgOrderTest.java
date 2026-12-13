package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link TaskSignService#removeSign} 减签引擎实参顺序行为锁定。
 *
 * <p>存量缺陷：引擎签名 removeSign(instId, stepId, targetUserId)，但调用点曾传
 * (taskId, targetUserId, opinion)——把任务ID当实例ID、目标用户当步骤ID、意见当目标用户，
 * 引擎按 processInstanceId=taskId 查无任务必抛异常，减签从未可用。
 * 修正后改用同方法内已查出的 task.getInstid()/getStepid() 与 targetUserId。
 */
@Tag("dev")
@DisplayName("TaskSignService 减签实参顺序（instId, stepId, targetUserId）")
class TaskSignServiceRemoveSignArgOrderTest {

    private static final String TASK_ID = "task-1";
    private static final String TARGET_USER_ID = "2002";

    private final FlowableEngineGateway engine = mock(FlowableEngineGateway.class);
    private final OpinionRepository opinionRepository = mock(OpinionRepository.class);
    private final StepSignUserRepository stepSignUserRepository = mock(StepSignUserRepository.class);
    private final SysUserRepository sysUserRepository = mock(SysUserRepository.class);
    private final TempSignUserRepository tempSignUserRepository = mock(TempSignUserRepository.class);
    private final TaskSupportService taskSupportService = mock(TaskSupportService.class);
    private final StepInstanceRepository stepInstanceRepository = mock(StepInstanceRepository.class);

    private final TaskSignService service = new TaskSignService(engine, opinionRepository,
            stepSignUserRepository, sysUserRepository, tempSignUserRepository,
            taskSupportService, stepInstanceRepository);

    private static StepSignUser task() {
        StepSignUser task = new StepSignUser();
        task.setInstid("inst-1");
        task.setStepid("step-1");
        task.setTaskId(TASK_ID);
        return task;
    }

    @Test
    @DisplayName("removeSign：引擎收到 (task.instid, task.stepid, targetUserId)，不再误传 taskId/opinion")
    void 减签实参顺序() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(task());

        service.removeSign(TASK_ID, TARGET_USER_ID, "减签意见", "1001");

        verify(engine).removeSign("inst-1", "step-1", TARGET_USER_ID);
    }

    @Test
    @DisplayName("removeSign：三参重载（opinion=null）同样按 (instId, stepId, targetUserId) 下发")
    void 减签三参重载实参顺序() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(task());

        service.removeSign(TASK_ID, TARGET_USER_ID, "1001");

        verify(engine).removeSign("inst-1", "step-1", TARGET_USER_ID);
    }

    @Test
    @DisplayName("removeSign：任务不存在时抛业务异常，不调用引擎")
    void 减签任务不存在() {
        when(stepSignUserRepository.findByTaskId(TASK_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.removeSign(TASK_ID, TARGET_USER_ID, "意见", "1001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("任务不存在: " + TASK_ID);
    }
}