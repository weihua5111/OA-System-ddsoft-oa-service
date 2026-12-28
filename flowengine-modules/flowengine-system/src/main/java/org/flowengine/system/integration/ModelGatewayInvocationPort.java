package org.flowengine.system.integration;

import java.util.List;
import java.util.Locale;

/**
 * Model Gateway 真实模型调用端口。
 *
 * <p>system 模块只依赖 workai-domain 的端口契约，不复制 HTTP 客户端；
 * 生产实现由 {@link WorkAiModelGatewayAdapter} 委托给既有
 * {@code OpenAiCompatibleLlmGateway}（实现 {@code AiLlmGateway}）。
 *
 * <p>20261227-chenweihua（STUDIO-AI-07）：在保持旧 {@code invoke(InvocationRequest)}
 * 与 13 参 {@link InvocationRequest} 兼容的前提下，扩展对话式/多模态/结构化输出/
 * 工具/流式/超时能力：
 * <ul>
 *   <li>{@code system}：系统提示词；</li>
 *   <li>{@code messages}：system/user/assistant/tool 多轮消息，user.images 透传图片 URL 或
 *       {@code data:image/...} data URL；</li>
 *   <li>{@code capability}：能力位（chat / vision 等），由路由层按
 *       {@code sys_model_endpoint.capabilities} 精确 contains 匹配；</li>
 *   <li>{@code responseFormat} / {@code responseSchema}：text / json_object / json_schema；</li>
 *   <li>{@code tools}、{@code stream}、{@code timeoutMs}；</li>
 *   <li>返回 content / reasoning / toolCalls / usage / finishReason；流式经 {@link StreamListener} 回调。</li>
 * </ul>
 */
public interface ModelGatewayInvocationPort {

    /** 对话消息（20261227-chenweihua）：images 仅 user 使用，元素为 http(s) URL 或 data:image/... 数据地址。 */
    record ChatMessage(String role, String content, String reasoning, List<ToolCall> toolCalls,
                       String toolCallId, List<String> images) {
        public static ChatMessage system(String content) {
            return new ChatMessage("system", content, null, null, null, null);
        }

        public static ChatMessage user(String content) {
            return user(content, null);
        }

        public static ChatMessage user(String content, List<String> images) {
            return new ChatMessage("user", content, null, null, null,
                    images == null || images.isEmpty() ? null : List.copyOf(images));
        }

        public static ChatMessage assistant(String content, String reasoning, List<ToolCall> toolCalls) {
            return new ChatMessage("assistant", content, reasoning, toolCalls, null, null);
        }

        public static ChatMessage tool(String toolCallId, String content) {
            return new ChatMessage("tool", content, null, null, toolCallId, null);
        }
    }

    /** 工具调用结果 / 定义（20261227-chenweihua）。 */
    record ToolCall(String id, String name, String arguments) {
    }

    record ToolDefinition(String name, String description, String parametersJson) {
    }

    /**
     * 模型调用请求。旧 13 参构造保持兼容（responseFormat=text、无消息列表/工具、非流式、超时沿用网关配置）。
     */
    record InvocationRequest(
            Long endpointId,
            String endpointCode,
            String endpointProvider,
            int priority,
            int weight,
            String baseUrl,
            String protocolType,
            String apiKey,
            String modelKey,
            String capability,
            String prompt,
            int maxTokens,
            double temperature,
            String system,
            List<ChatMessage> messages,
            String responseFormat,
            String responseSchema,
            List<ToolDefinition> tools,
            boolean stream,
            long timeoutMs) {

        /** 20261227-chenweihua：旧签名兼容构造（单 prompt 调用路径保持不变）。 */
        public InvocationRequest(Long endpointId, String endpointCode, String endpointProvider,
                                 int priority, int weight, String baseUrl, String protocolType,
                                 String apiKey, String modelKey, String capability, String prompt,
                                 int maxTokens, double temperature) {
            this(endpointId, endpointCode, endpointProvider, priority, weight, baseUrl, protocolType,
                    apiKey, modelKey, capability, prompt, maxTokens, temperature,
                    null, null, "text", null, null, false, 0L);
        }

        public InvocationRequest {
            messages = messages == null ? List.of() : List.copyOf(messages);
            tools = tools == null ? List.of() : List.copyOf(tools);
            responseFormat = responseFormat == null || responseFormat.isBlank()
                    ? "text" : responseFormat.trim().toLowerCase(Locale.ROOT);
            responseSchema = responseSchema == null || responseSchema.isBlank() ? null : responseSchema.trim();
            system = system == null || system.isBlank() ? null : system;
            timeoutMs = Math.max(0L, timeoutMs);
        }
    }

    /**
     * 调用结果。旧 6 参构造保持兼容；新增 toolCalls（20261227-chenweihua）。
     */
    record InvocationResult(
            String content,
            String reasoning,
            int promptTokens,
            int completionTokens,
            boolean usageMeasured,
            String finishReason,
            List<ToolCall> toolCalls) {

        public InvocationResult(String content, String reasoning, int promptTokens, int completionTokens,
                                boolean usageMeasured, String finishReason) {
            this(content, reasoning, promptTokens, completionTokens, usageMeasured, finishReason, List.of());
        }

        public InvocationResult {
            content = content == null ? "" : content;
            toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
        }
    }

    /** 流式事件（20261227-chenweihua）：type=delta/reasoning/done/tool_calls。 */
    record StreamEvent(String type, String delta, String reasoning, List<ToolCall> toolCalls,
                       int promptTokens, int completionTokens, String finishReason) {
        public static StreamEvent delta(String delta) {
            return new StreamEvent("delta", delta, null, null, 0, 0, null);
        }

        public static StreamEvent reasoning(String reasoning) {
            return new StreamEvent("reasoning", null, reasoning, null, 0, 0, null);
        }

        public static StreamEvent done(String finishReason, int promptTokens, int completionTokens) {
            return new StreamEvent("done", null, null, null, promptTokens, completionTokens, finishReason);
        }

        public static StreamEvent toolCalls(List<ToolCall> toolCalls) {
            return new StreamEvent("tool_calls", null, null, toolCalls, 0, 0, null);
        }
    }

    /** 流式回调；默认 cancelled=false，调用方可按线程中断/连接断开置 true 终止上游读取。 */
    @FunctionalInterface
    interface StreamListener {
        void onEvent(StreamEvent event);

        default boolean cancelled() {
            return false;
        }
    }

    /**
     * 调用上游模型。限流/超时/协议不支持/上游失败由既有网关以
     * {@code org.flowengine.workai.domain.error.WaChatException} 抛出。
     */
    InvocationResult invoke(InvocationRequest request);

    /**
     * 20261227-chenweihua：带流式回调的调用；默认委托旧 {@link #invoke(InvocationRequest)}
     * 保持对既有测试桩/实现的兼容。
     */
    default InvocationResult invoke(InvocationRequest request, StreamListener listener) {
        return invoke(request);
    }

    /** 多端点排序（优先级 + 权重轮询 + 熔断后置）；默认按原顺序返回以兼容桩实现 */
    default List<String> rankEndpoints(List<InvocationRequest> candidates) {
        return candidates == null ? List.of()
                : candidates.stream().map(InvocationRequest::endpointCode).toList();
    }

    /** 端点调用成功/失败健康上报；默认 no-op */
    default void reportEndpointHealth(String endpointCode, boolean success) {
    }
}
