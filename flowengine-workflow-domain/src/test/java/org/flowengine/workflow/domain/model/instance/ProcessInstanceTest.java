package org.flowengine.workflow.domain.model.instance;

import org.flowengine.workflow.domain.model.task.TaskAction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * {@link ProcessInstance} 的核心状态规则测试。
 *
 * <p>测试只使用领域对象，不加载 Spring 或流程引擎，避免基础设施升级影响领域规则验证。</p>
 */
@Tag("dev")
@Tag("local")
class ProcessInstanceTest {

    @Test
    @DisplayName("运行中的流程可以取消并记录取消信息")
    void shouldCancelRunningInstance() {
        ProcessInstance instance = ProcessInstance.builder()
                .status(ProcessInstance.STATUS_RUNNING)
                .build();

        instance.cancel("申请人撤回", "user-1");

        assertThat(instance.getStatus()).isEqualTo(ProcessInstance.STATUS_CANCELLED);
        assertThat(instance.getCancelReason()).isEqualTo("申请人撤回");
        assertThat(instance.getCancelUserId()).isEqualTo("user-1");
        assertThat(instance.getEndTime()).isNotNull();
        assertThat(instance.isCompleted()).isTrue();
    }

    @Test
    @DisplayName("非运行状态的流程不能取消")
    void shouldRejectCancelWhenInstanceIsNotRunning() {
        ProcessInstance instance = ProcessInstance.builder()
                .status(ProcessInstance.STATUS_COMPLETED)
                .build();

        assertThatIllegalStateException()
                .isThrownBy(() -> instance.cancel("重复撤回", "user-1"))
                .withMessage("流程实例已完成，无法取消");
    }

    @Test
    @DisplayName("执行任务时合并变量且保留原有变量")
    void shouldMergeVariablesWhenExecutingTask() {
        Map<String, Object> originalVariables = new HashMap<>();
        originalVariables.put("amount", 100);
        originalVariables.put("department", "研发部");
        ProcessInstance instance = ProcessInstance.builder()
                .status(ProcessInstance.STATUS_RUNNING)
                .variables(originalVariables)
                .build();
        TaskAction action = TaskAction.builder()
                .variables(Map.of("amount", 200, "approved", true))
                .build();

        instance.executeTask("task-1", action);

        assertThat(instance.getVariables())
                .containsEntry("amount", 200)
                .containsEntry("department", "研发部")
                .containsEntry("approved", true);
    }

    @Test
    @DisplayName("挂起冻结只改 hold_up_status，不改业务阶段 status")
    void shouldHoldUpAndUnholdUpWithoutChangingStatus() {
        ProcessInstance instance = ProcessInstance.builder()
                .status(ProcessInstance.STATUS_RUNNING)
                .build();

        instance.holdUp();
        assertThat(instance.isHeldUp()).isTrue();
        assertThat(instance.getHoldUpStatus()).isEqualTo(1);
        assertThat(instance.getStatus()).isEqualTo(ProcessInstance.STATUS_RUNNING);
        assertThat(instance.isRunning()).isTrue();

        instance.unholdUp();
        assertThat(instance.isHeldUp()).isFalse();
        assertThat(instance.getHoldUpStatus()).isEqualTo(0);
        assertThat(instance.getStatus()).isEqualTo(ProcessInstance.STATUS_RUNNING);
    }

    @Test
    @DisplayName("终止实例重启后回到进行中并解冻")
    void shouldRestartTerminatedInstance() {
        ProcessInstance instance = ProcessInstance.builder()
                .status(ProcessInstance.STATUS_TERMINATED)
                .holdUpStatus(1)
                .endTime(LocalDateTime.now())
                .build();

        instance.restart();
        assertThat(instance.getStatus()).isEqualTo(ProcessInstance.STATUS_RUNNING);
        assertThat(instance.getEndTime()).isNull();
        assertThat(instance.isHeldUp()).isFalse();
    }
}
