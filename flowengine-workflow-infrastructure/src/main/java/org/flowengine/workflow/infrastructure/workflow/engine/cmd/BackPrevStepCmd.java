package org.flowengine.workflow.infrastructure.workflow.engine.cmd;

import org.flowable.common.engine.impl.interceptor.Command;
import org.flowable.common.engine.impl.interceptor.CommandContext;
import org.flowable.engine.ProcessEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 退回上一步命令 — 已废弃死代码（桩）。
 *
 * <p>Flowable 8 不再支持原内部 Command API；全仓库无任何 {@code new BackPrevStepCmd(...)} 调用。
 * 真实退回请使用：
 * <ul>
 *   <li>{@code ProcessRejectDomainService} / {@code FlowableEngineService.rejectToPreviousStep}</li>
 *   <li>{@code TaskApplicationService.rejectTask} / {@code handleBackTask}</li>
 * </ul>
 *
 * <p>开发时间：2026-09-11 — 审计确认无调用面，标记废弃；保留类仅为避免外部反射/文档链接断裂。
 *
 * @author ChenWeihua
 * @since JDK 25
 * @deprecated 使用 ProcessRejectDomainService / FlowableEngineService 退回 API
 */
@Deprecated(forRemoval = true, since = "2026-09-11")
public class BackPrevStepCmd implements Command<Void> {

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
    public Void execute(CommandContext commandContext) {
        log.error("BackPrevStepCmd 已废弃且无实现: taskId={}, targetNodeId={}, engine={}",
                taskId, targetNodeId, processEngine != null ? processEngine.getName() : null);
        throw new UnsupportedOperationException(
                "BackPrevStepCmd 已废弃。请使用 ProcessRejectDomainService / "
                        + "FlowableEngineService.rejectToPreviousStep 实施退回");
    }
}
