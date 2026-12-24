package org.flowengine.workai.application.support;

import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.WaUsage;
import org.flowengine.workai.domain.port.WaStreamListener;

/**
 * AI 助手事件汇（SSE 控制器或同步收集器实现）。
 * 继承 WaStreamListener 复用 onDelta/onReasoning/onUsage/onDone/cancelled。
 */
public interface AiChatSink extends WaStreamListener {

    /** 会话/消息/运行等元信息（流开始后立即发一次） */
    default void onMeta(Map<String, Object> meta) {
    }

    /** 工具调用过程事件：phase=start|end */
    default void onTool(Map<String, Object> event) {
    }

    /** 知识库引用来源（在模型回答前下发一次） */
    default void onCitation(List<Map<String, Object>> items) {
    }

    /** 写操作审批单已创建 */
    default void onApproval(Map<String, Object> approval) {
    }

    /** 结构化错误（在连接断开前发出） */
    default void onError(String code, String message) {
    }

    static AiChatSink silent() {
        return new AiChatSink() {
            @Override
            public void onDelta(String text) {
            }

            @Override
            public void onUsage(WaUsage usage) {
            }

            @Override
            public void onDone(String finishReason) {
            }

            @Override
            public boolean cancelled() {
                return false;
            }
        };
    }
}