package org.flowengine.common.config;

/**
 * 舱壁模式线程池常量
 *
 * <p>定义线程池Bean名称和线程名前缀，供@Async注解和代码引用使用。
 *
 * @author 陈伟华
 */
public final class BulkheadExecutorConstants {

    private BulkheadExecutorConstants() {
    }

    // ==================== Bean名称常量 ====================

    /** 高优先级执行器Bean名称 */
    public static final String HIGH_PRIORITY_EXECUTOR = "highPriorityExecutor";

    /** 普通优先级执行器Bean名称 */
    public static final String NORMAL_PRIORITY_EXECUTOR = "normalPriorityExecutor";

    /** 低优先级执行器Bean名称 */
    public static final String LOW_PRIORITY_EXECUTOR = "lowPriorityExecutor";

    /** 全局默认执行器Bean名称（供 @Async 默认查找） */
    public static final String DEFAULT_EXECUTOR = "taskExecutor";

    // ==================== 线程名前缀常量 ====================

    /** 高优先级线程名前缀 */
    public static final String HIGH_PRIORITY_PREFIX = "high-priority-";

    /** 普通优先级线程名前缀 */
    public static final String NORMAL_PRIORITY_PREFIX = "normal-priority-";

    /** 低优先级线程名前缀 */
    public static final String LOW_PRIORITY_PREFIX = "low-priority-";

    /** 全局默认线程名前缀 */
    public static final String DEFAULT_PRIORITY_PREFIX = "default-async-";
}
