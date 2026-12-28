package org.flowengine.studio.application.ai.generation;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 生成取消令牌：SSE 断开/超时、显式 cancel 均置位；编排器在每个阶段检查点与模型调用前后检查，
 * 传播到模型端口（模型端口持有同一令牌，可中断上游调用）。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public final class GenerationCancelToken {

    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    public void cancel() {
        cancelled.set(true);
    }

    /** 令牌置位或当前线程已被中断（Future.cancel(true) / SSE 超时）均视为取消。 */
    public boolean isCancelled() {
        return cancelled.get() || Thread.currentThread().isInterrupted();
    }

    public void throwIfCancelled() {
        if (isCancelled()) {
            throw new GenerationException.Cancelled("生成已取消");
        }
    }
}
