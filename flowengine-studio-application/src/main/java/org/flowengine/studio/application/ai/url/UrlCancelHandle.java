package org.flowengine.studio.application.ai.url;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 20261227-chenweihua STUDIO-AI-22：抓取/复刻运行取消句柄（线程安全；取消时终止抓取子进程）。
 */
public class UrlCancelHandle {

    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final List<Runnable> cancelActions = new CopyOnWriteArrayList<>();

    public boolean isCancelled() {
        return cancelled.get();
    }

    public void cancel() {
        if (cancelled.compareAndSet(false, true)) {
            for (Runnable action : cancelActions) {
                try {
                    action.run();
                } catch (RuntimeException ignored) {
                    // 取消动作失败不影响取消状态
                }
            }
            cancelActions.clear();
        }
    }

    /** 注册取消回调（如销毁子进程）；已取消则立即执行。 */
    public void onCancel(Runnable action) {
        if (action == null) {
            return;
        }
        if (cancelled.get()) {
            try {
                action.run();
            } catch (RuntimeException ignored) {
                // ignore
            }
            return;
        }
        cancelActions.add(action);
        if (cancelled.get() && cancelActions.remove(action)) {
            try {
                action.run();
            } catch (RuntimeException ignored) {
                // ignore
            }
        }
    }

    public void clearCancelActions() {
        cancelActions.clear();
    }

    public void throwIfCancelled() {
        if (cancelled.get()) {
            throw new UrlException(UrlConstants.ERR_CANCELLED, "复刻任务已取消");
        }
    }
}
