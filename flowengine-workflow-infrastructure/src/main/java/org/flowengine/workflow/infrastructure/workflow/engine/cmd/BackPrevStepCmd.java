package org.flowengine.workflow.infrastructure.workflow.engine.cmd;

import org.flowable.common.engine.api.FlowableObjectNotFoundException;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.task.api.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 退回上一步命令 - Flowable 8 Command 实现（桩）
 *
 * <p>Flowable 8 对内部 Command API 进行了大幅重构，原有的内部 API（如 CommandContextUtil、
 * Execution.setCurrentFlowElement、RuntimeService.executeActivityInCompensation 等）已不可用。
 * 任务回退功能需要通过 Flowable 提供的公开 API 重新实现。
 *
 * <p>当前实现为桩，仅记录日志并抛出 UnsupportedOperationException。
 * 如需完整实现，建议通过 Flowable 8 的流程迁移（Process Instance Migration）机制
 * 或自定义 FlowElement 实现回退逻辑。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public class BackPrevStepCmd implements org.flowable.common.engine.impl.interceptor.Command<Void> {

    private static final Logger log = LoggerFactory.getLogger(BackPrevStepCmd.class);

    private final ProcessEngine processEngine;
    private final String taskId;
    private final String targetNodeId;

    public BackPrevStepCmd(ProcessEngine processEngine, String taskId, String targetNodeId) {
        this.processEngine = processEngine;
        this.taskId = taskId;
        this.targetNodeId = targetNodeId;
    }

    @Override
    public Void execute(org.flowable.common.engine.impl.interceptor.CommandContext commandContext) {
        log.info("BackPrevStepCmd execute called: taskId={}, targetNodeId={}", taskId, targetNodeId);

        TaskService taskService = processEngine.getTaskService();
        RuntimeService runtimeService = processEngine.getRuntimeService();

        Task task = taskService.createTaskQuery()
                .taskId(taskId)
                .singleResult();

        if (task == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }

        log.warn("BackPrevStepCmd 退回上一步功能暂未完全实现，请使用 ProcessRejectDomainService 提供的退回能力");
        throw new UnsupportedOperationException(
                "BackPrevStepCmd 退回上一步功能暂未实现，请通过 ProcessRejectDomainService 实施退回操作"
        );
    }
}
