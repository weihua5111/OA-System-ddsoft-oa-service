package org.flowengine.workai.domain.port;

import java.util.List;
import java.util.Set;

import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;

/**
 * OpenAI 兼容协议网关端口：流式对话（含工具调用增量）、向量化、连通性测试。
 */
public interface AiLlmGateway {

    /** role: system / user / assistant / tool；images 仅 user 使用（图片 URL 或 data:image/... 基址） */
    record ChatMessage(String role, String content, String reasoning, List<ToolCall> toolCalls, String toolCallId,
                       List<String> images) {
        public static ChatMessage system(String content) {
            return new ChatMessage("system", content, null, null, null, null);
        }

        public static ChatMessage user(String content) {
            return user(content, null);
        }

        public static ChatMessage user(String content, List<String> images) {
            return new ChatMessage("user", content, null, null, null,
                    images == null || images.isEmpty() ? null : images);
        }

        public static ChatMessage assistant(String content, String reasoning, List<ToolCall> toolCalls) {
            return new ChatMessage("assistant", content, reasoning, toolCalls, null, null);
        }

        public static ChatMessage tool(String toolCallId, String content) {
            return new ChatMessage("tool", content, null, null, toolCallId, null);
        }
    }

    record ToolCall(String id, String name, String arguments) {
    }

    record ToolSpec(String name, String description, String parametersJson) {
    }

    /**
     * 20261227-chenweihua：对话调用可选参数（结构化输出 / 单次超时）。
     * 缺省 responseFormat=text（不发送 response_format，保持既有请求体不变）。
     */
    record StreamOptions(String responseFormat, String responseSchemaJson, Long timeoutMs) {
        public static final StreamOptions DEFAULT = new StreamOptions(null, null, null);

        public StreamOptions {
            responseFormat = responseFormat == null || responseFormat.isBlank()
                    ? "text" : responseFormat.trim().toLowerCase(java.util.Locale.ROOT);
            responseSchemaJson = responseSchemaJson == null || responseSchemaJson.isBlank()
                    ? null : responseSchemaJson.trim();
            if (timeoutMs != null && timeoutMs <= 0) {
                timeoutMs = null;
            }
        }
    }

    record Usage(int promptTokens, int completionTokens) {
    }

    record StreamResult(String content, String reasoning, List<ToolCall> toolCalls, Usage usage,
                        String finishReason) {
    }

    /**
     * 流式调用；增量回调 listener，结束后返回聚合结果（含工具调用与用量）。
     * listener 为 null 时静默累积（自动化/评测/同步场景）。
     */
    StreamResult stream(ModelConnection connection, List<ChatMessage> messages, List<ToolSpec> tools,
                        int maxTokens, double temperature, WaStreamListener listener);

    /**
     * 20261227-chenweihua：带可选参数（responseFormat / responseSchema / timeoutMs）的流式调用。
     * 默认委托旧签名保持对既有实现与测试桩的兼容；真实网关实现覆写本方法。
     */
    default StreamResult stream(ModelConnection connection, List<ChatMessage> messages, List<ToolSpec> tools,
                                int maxTokens, double temperature, StreamOptions options, WaStreamListener listener) {
        return stream(connection, messages, tools, maxTokens, temperature, listener);
    }

    /** 文本向量化；模型未配置或上游不支持时返回空列表 */
    List<List<Float>> embed(ModelConnection connection, List<String> inputs);

    /** 连通性测试：发一条极短对话，返回模型回复的前 100 字 */
    String testConnection(ModelConnection connection);

    /** 多端点负载均衡候选（端点级调度参数，不含密钥披露） */
    record EndpointCandidate(String endpointCode, String baseUrl, String apiKey, String modelKey,
                             String protocolType, long readTimeoutMs, int weight, int priority) {
    }

    /** 当前网关支持的协议类型集合（如 OPENAI_COMPATIBLE / ANTHROPIC）；默认仅兼容协议以兼容测试桩 */
    default Set<String> supportedProtocols() {
        return Set.of("OPENAI_COMPATIBLE");
    }

    /** 多端点排序（优先级 + 权重轮询 + 熔断端点后置）；默认按原顺序返回以兼容测试桩 */
    default List<String> rankEndpoints(List<EndpointCandidate> candidates) {
        return candidates == null ? List.of()
                : candidates.stream().map(EndpointCandidate::endpointCode).toList();
    }

    /** 端点调用结果健康上报，用于熔断与半开恢复；默认 no-op */
    default void reportEndpointHealth(String endpointCode, boolean success) {
    }
}