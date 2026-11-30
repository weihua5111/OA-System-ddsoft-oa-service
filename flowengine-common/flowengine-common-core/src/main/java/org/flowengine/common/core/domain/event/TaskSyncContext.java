package org.flowengine.common.core.domain.event;

/**
 * 任务同步的线程上下文（20261130-chenweihua）。
 *
 * <p>双向同步必须能区分「用户在原系统编辑」与「总表回写触发的原系统编辑」，
 * 否则回写到原系统后原系统又发布正向事件，两个系统互相覆盖形成死循环。
 * Spring 的 {@code @EventListener} 默认是同步调用，监听器与原服务处于同一线程，
 * 因此 ThreadLocal 足以传递这个标记。
 *
 * <p>用法（监听方）：
 * <pre>{@code
 * TaskSyncContext.setBackSync(true);
 * try {
 *     taskService.applyCenterUpdate(event);
 * } finally {
 *     TaskSyncContext.clear();
 * }
 * }</pre>
 */
public final class TaskSyncContext {

    private static final ThreadLocal<Boolean> BACK_SYNC = new ThreadLocal<>();

    private TaskSyncContext() {
    }

    public static boolean isBackSync() {
        return Boolean.TRUE.equals(BACK_SYNC.get());
    }

    public static void setBackSync(boolean value) {
        BACK_SYNC.set(value);
    }

    public static void clear() {
        BACK_SYNC.remove();
    }
}
