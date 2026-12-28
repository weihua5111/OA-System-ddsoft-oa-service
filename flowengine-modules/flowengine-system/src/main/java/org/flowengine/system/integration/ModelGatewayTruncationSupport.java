package org.flowengine.system.integration;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.integration.ModelGatewayInvocationPort.ChatMessage;
import org.flowengine.system.integration.ModelGatewayInvocationPort.InvocationRequest;
import org.flowengine.system.integration.ModelGatewayInvocationPort.InvocationResult;
import org.flowengine.system.integration.ModelGatewayInvocationPort.StreamListener;
import org.flowengine.system.integration.ModelGatewayInvocationPort.ToolCall;

import java.util.ArrayList;
import java.util.List;

/**
 * 20261227-chenweihua（STUDIO-AI-07）：长输出截断检测与分片续写。
 *
 * <p>语义：调用方必须检查 {@code finishReason}；当上游返回 {@code length}/{@code max_tokens}
 * （达到 max_tokens 截断）时，把已输出内容作为 assistant 消息、追加续写 user 消息后重试，
 * 最多续写 {@code maxContinuations} 次；仍被截断则明确抛出
 * {@code [MODEL_OUTPUT_TRUNCATED]}，绝不把半截结果当成功返回。
 */
public final class ModelGatewayTruncationSupport {

    public static final String CODE_OUTPUT_TRUNCATED = "MODEL_OUTPUT_TRUNCATED";
    public static final int DEFAULT_MAX_CONTINUATIONS = 2;
    public static final String CONTINUATION_PROMPT =
            "上一段输出因长度限制被截断。请紧接中断位置继续输出剩余内容，保持相同格式，不要重复已输出的内容。";

    private ModelGatewayTruncationSupport() {
    }

    /** 上游 finishReason 是否表示被截断。 */
    public static boolean isTruncated(String finishReason) {
        if (finishReason == null) {
            return false;
        }
        String reason = finishReason.trim().toLowerCase(java.util.Locale.ROOT);
        return "length".equals(reason) || "max_tokens".equals(reason) || "model_length".equals(reason);
    }

    /**
     * 带分片续写的端口调用。非流式语义（listener 可为 null；续写片段都走同一端口/failover 管线）。
     */
    public static InvocationResult invokeWithContinuation(ModelGatewayInvocationPort port,
                                                          InvocationRequest base,
                                                          int maxContinuations,
                                                          StreamListener listener) {
        if (port == null || base == null) {
            throw new ServiceException("[MODEL_REQUEST_INVALID] 截断续写需要有效的端口与请求");
        }
        int limit = Math.max(0, maxContinuations);
        StringBuilder content = new StringBuilder();
        StringBuilder reasoning = new StringBuilder();
        int promptTokens = 0;
        int completionTokens = 0;
        boolean measured = false;
        List<ToolCall> lastToolCalls = List.of();
        String finishReason = null;
        InvocationRequest current = base;

        for (int slice = 0; slice <= limit; slice++) {
            InvocationResult result = slice == 0
                    ? port.invoke(current, listener)
                    : port.invoke(current, null);
            String piece = result.content() == null ? "" : result.content();
            content.append(piece);
            if (result.reasoning() != null && !result.reasoning().isEmpty()) {
                reasoning.append(result.reasoning());
            }
            promptTokens += Math.max(0, result.promptTokens());
            completionTokens += Math.max(0, result.completionTokens());
            measured = measured || result.usageMeasured();
            lastToolCalls = result.toolCalls();
            finishReason = result.finishReason();
            if (!isTruncated(finishReason)) {
                return new InvocationResult(content.toString(), reasoning.length() == 0 ? null : reasoning.toString(),
                        promptTokens, completionTokens, measured, finishReason, lastToolCalls);
            }
            if (slice < limit) {
                current = continuationRequest(current, piece);
            }
        }
        throw new ServiceException("[" + CODE_OUTPUT_TRUNCATED + "] 模型输出在 " + (limit + 1)
                + " 个分片后仍被截断（finishReason=" + finishReason + "）");
    }

    /** 基于上一片内容构造续写请求（追加 assistant 片段 + user 续写指令）。 */
    public static InvocationRequest continuationRequest(InvocationRequest base, String partialContent) {
        List<ChatMessage> messages = new ArrayList<>();
        if (base.messages() != null && !base.messages().isEmpty()) {
            messages.addAll(base.messages());
        } else {
            messages.add(ChatMessage.user(base.prompt() == null ? "" : base.prompt()));
        }
        messages.add(ChatMessage.assistant(partialContent == null ? "" : partialContent, null, null));
        messages.add(ChatMessage.user(CONTINUATION_PROMPT));
        return new InvocationRequest(
                base.endpointId(), base.endpointCode(), base.endpointProvider(), base.priority(), base.weight(),
                base.baseUrl(), base.protocolType(), base.apiKey(), base.modelKey(), base.capability(),
                base.prompt(), base.maxTokens(), base.temperature(),
                base.system(), messages, base.responseFormat(), base.responseSchema(),
                base.tools(), base.stream(), base.timeoutMs());
    }
}
