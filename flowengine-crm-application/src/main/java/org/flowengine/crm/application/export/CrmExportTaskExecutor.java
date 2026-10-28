package org.flowengine.crm.application.export;

import java.util.concurrent.ExecutorService;

/**
 * CRM 导出任务的执行器。
 *
 * <p>20261026-chenweihua：单独包一层而不是直接注入 {@link ExecutorService} ——
 * 容器里有多个 {@code ExecutorService} 类型的 Bean（工作流、编排、命令各一个），
 * 按类型注入会歧义，按名字注入又得用 {@code @Qualifier} 把「是哪个池」这件事写进字段上。
 * 用一个专属类型把这个池包起来，构造注入就能按类型唯一确定，不会有歧义。
 */
public class CrmExportTaskExecutor {

    /** 底层线程池 */
    private final ExecutorService delegate;

    public CrmExportTaskExecutor(ExecutorService delegate) {
        this.delegate = delegate;
    }

    /**
     * 提交一个导出任务。
     *
     * <p>任务内部的异常由任务自己兜住（写失败状态），线程池不吞异常 ——
     * 但导出任务的失败必须落到导出记录上，不能只躺在日志里。
     */
    public void execute(Runnable task) {
        delegate.submit(task);
    }
}
