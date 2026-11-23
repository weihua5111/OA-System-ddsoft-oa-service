package org.flowengine.workai.domain.port;

import org.flowengine.workai.domain.model.WaUsage;

/**
 * 流式回复的消费端（端口）。
 *
 * <p>上游每吐一段正文回调 {@link #onDelta}，结束时回调 {@link #onUsage} + {@link #onDone}。
 * 回调里抛异常视为「消费端已不可用」，实现方应当终止上游读取 —— 这是浏览器断开后的唯一止损点，
 * 否则模型会继续算下去、token 继续计费。
 */
public interface WaStreamListener {

    /** 增量正文（上游单帧可能含多字，也可能只有一个标点） */
    void onDelta(String text);

    /**
     * 思维链/推理过程增量。默认丢弃：不是所有模型都返回 reasoning，
     * 早点做成 no-op 可以让前端先不接这一路。
     */
    default void onReasoning(String text) {
        // 默认不消费
    }

    /** 结束后回传用量；上游未回传时给 {@link WaUsage#UNKNOWN} */
    void onUsage(WaUsage usage);

    /** 正常结束（finish_reason 可能为空，例如被上游软截断） */
    void onDone(String finishReason);

    /**
     * 是否已被调用方取消。实现方在读流循环里逐帧检查，
     * 命中即停止读取并抛出取消异常 —— 不做主动 kill 线程，避免上游连接状态不可控。
     */
    boolean cancelled();
}
