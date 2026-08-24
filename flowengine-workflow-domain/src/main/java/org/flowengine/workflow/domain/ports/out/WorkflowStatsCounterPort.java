package org.flowengine.workflow.domain.ports.out;

/**
 * Workflow 统计计数器端口
 * 
 * <p>将 WorkflowStatsCounterService 的职责提升到 Domain 层，
 * 使统计计数能力可被 Domain Service 调用。
 */
public interface WorkflowStatsCounterPort {

    /** 获取用户待办数 */
    long getTodoCount(String userId);

    /** 获取用户已办数 */
    long getDoneCount(String userId);

    /** 获取用户申请数 */
    long getApplyCount(String userId);

    /** 获取用户抄送数 */
    long getCcCount(String userId);

    /** 任务创建时更新计数器 */
    void onTaskCreated(String userId, String procKey);

    /** 任务完成时更新计数器 */
    void onTaskCompleted(String userId, String procKey);

    /** 流程启动时更新计数器 */
    void onProcessStarted(String userId);

    /** 初始化用户计数器（从 DB 恢复） */
    void initializeFromDb(String userId, long todo, long done, long apply, long cc);

    /** 重置用户计数器 */
    void resetUser(String userId);
}
