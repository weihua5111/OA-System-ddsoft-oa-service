package org.flowengine.studio.application.ai.generation;

import java.util.function.Consumer;

/**
 * 20261228-AI16：流式增量合并器（SSE 背压优化）。
 * <p>
 * 模型流式输出按 token 回传，分片粒度常见 1~10 字符；逐片 SSE 推送会产生大量小帧与刷新，
 * 客户端读取慢时还会把每个小帧的发送都压在生成线程上。本合并器按「累计字符数达到上限」
 * 或「距上次下发超过时间窗」二选一触发下发，把每轮模型调用的 SSE delta 帧数收敛到有界速率，
 * 同时保持增量文本顺序与总内容不变。缓存上限 {@link #MAX_BUFFER_CHARS} 字符，
 * 慢客户端时生成线程在下发点自然阻塞（背压），不会无界堆积内存。
 */
final class GenerationDeltaCoalescer {

    /** 单次下发累计字符阈值（与 MAX_DELTA_CHARS 取同一量级，避免超长帧）。 */
    static final int MAX_BUFFER_CHARS = 180;
    /** 下发时间窗：距上次下发超过该时长即使未攒满也立即下发。 */
    static final long FLUSH_INTERVAL_NANOS = 120_000_000L;

    private final Consumer<String> sink;
    private final StringBuilder buffer = new StringBuilder();
    private long lastFlushNanos = System.nanoTime();
    private int acceptedFragments;
    private int emittedEvents;

    GenerationDeltaCoalescer(Consumer<String> sink) {
        this.sink = sink;
    }

    /** 接收一个模型流分片；空分片忽略。触发条件满足时立即下发。 */
    void accept(String fragment) {
        if (fragment == null || fragment.isEmpty()) {
            return;
        }
        acceptedFragments++;
        buffer.append(fragment);
        long now = System.nanoTime();
        if (buffer.length() >= MAX_BUFFER_CHARS || now - lastFlushNanos >= FLUSH_INTERVAL_NANOS) {
            flush(now);
        }
    }

    /** 流结束（或调用成功收尾）时把剩余缓冲下发；缓冲区为空不产生事件。 */
    void flush() {
        flush(System.nanoTime());
    }

    private void flush(long now) {
        lastFlushNanos = now;
        if (buffer.length() == 0) {
            return;
        }
        String text = buffer.toString();
        buffer.setLength(0);
        emittedEvents++;
        sink.accept(text);
    }

    int acceptedFragments() {
        return acceptedFragments;
    }

    int emittedEvents() {
        return emittedEvents;
    }
}
