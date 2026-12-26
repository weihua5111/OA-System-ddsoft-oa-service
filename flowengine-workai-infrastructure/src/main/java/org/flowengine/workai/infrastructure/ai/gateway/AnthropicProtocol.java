package org.flowengine.workai.infrastructure.ai.gateway;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.domain.model.WaUsage;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamResult;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolCall;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolSpec;
import org.flowengine.workai.domain.port.AiLlmGateway.Usage;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.flowengine.workai.infrastructure.support.WaHttpSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Anthropic Messages 原生协议适配器：/v1/messages 流式（system 顶层化、tool_use 与 thinking 增量聚合）。
 *
 * <p>20261225-chenweihua：与 OpenAI 兼容协议的线协议差异较大（鉴权头、system 位置、工具定义、
 * SSE 事件模型），独立实现以避免把兼容层写满条件分支；重试/限流/超时仍由外层网关统一施加。
 *
 * <p>Anthropic 官方不提供 Embeddings 端点，{@link #embed} 明确抛出不可重试错误，
 * 不用「假装成功」的空向量掩盖配置错误。
 */
@Component
public class AnthropicProtocol implements LlmProtocol {

    public static final String TYPE = "ANTHROPIC";
    private static final String ANTHROPIC_VERSION = "2023-06-01";
    private static final int DEFAULT_MAX_TOKENS = 4096;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final HttpClient client;

    @Autowired
    public AnthropicProtocol(WorkAiGatewayProperties props) {
        long connectTimeoutMs = GatewayTimeoutPolicy.connectTimeoutMs(props);
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public StreamResult stream(ProtocolRequest request, List<ChatMessage> messages, List<ToolSpec> tools,
                               int maxTokens, Double temperature, WaStreamListener listener) {
        ObjectNode payload = buildChatPayload(request, messages, tools, maxTokens, temperature);
        HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(messagesUrl(request.baseUrl())))
                .timeout(Duration.ofMillis(request.readTimeoutMs()))
                .header("x-api-key", request.apiKey())
                .header("anthropic-version", ANTHROPIC_VERSION)
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString(), StandardCharsets.UTF_8))
                .build();
        HttpResponse<InputStream> response;
        try {
            response = client.send(httpRequest, HttpResponse.BodyHandlers.ofInputStream());
        } catch (HttpConnectTimeoutException e) {
            throw GatewayRetryableException.connectionFailure("连接模型服务超时：" + safe(e.getMessage()), e);
        } catch (HttpTimeoutException e) {
            throw new WaChatException(WaErrorCode.AI_TIMEOUT,
                    "模型响应超时（" + seconds(request.readTimeoutMs()) + " 秒）", e);
        } catch (IOException e) {
            throw GatewayRetryableException.connectionFailure("连接模型服务失败：" + safe(e.getMessage()), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw WaChatException.aborted();
        }

        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            String text = WaHttpSupport.readBodyLimited(response.body(), 4096);
            String message = OpenAiCompatibleProtocol.upstreamErrorMessage(status, text);
            if (OpenAiCompatibleProtocol.isRetryableStatus(status)) {
                throw GatewayRetryableException.retryableStatus(status, message, retryAfterMs(response));
            }
            throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR, message);
        }
        try (InputStream body = response.body()) {
            return consumeSse(body, listener);
        } catch (IOException e) {
            throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR, "读取模型流失败：" + safe(e.getMessage()), e);
        }
    }

    @Override
    public List<List<Float>> embed(ProtocolRequest request, List<String> inputs) {
        throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR,
                "Anthropic 原生协议不提供向量化端点，请改用支持 Embedding 的模型协议");
    }

    /** 兼容用户填 https://api.anthropic.com 与 https://api.anthropic.com/v1 两种基址 */
    static String messagesUrl(String baseUrl) {
        String normalized = WaHttpSupport.normalizeBaseUrl(baseUrl);
        return normalized.endsWith("/v1") ? normalized + "/messages" : normalized + "/v1/messages";
    }

    private ObjectNode buildChatPayload(ProtocolRequest request, List<ChatMessage> messages, List<ToolSpec> tools,
                                        int maxTokens, Double temperature) {
        ObjectNode root = MAPPER.createObjectNode();
        root.put("model", request.modelKey());
        root.put("stream", true);
        root.put("max_tokens", maxTokens > 0 ? maxTokens : DEFAULT_MAX_TOKENS);
        if (temperature != null) {
            root.put("temperature", Math.max(0.0, Math.min(1.0, temperature)));
        }
        StringBuilder system = new StringBuilder();
        ArrayNode arr = root.putArray("messages");
        if (messages != null) {
            for (ChatMessage m : messages) {
                if ("system".equals(m.role())) {
                    if (m.content() != null && !m.content().isBlank()) {
                        if (system.length() > 0) {
                            system.append("\n\n");
                        }
                        system.append(m.content());
                    }
                    continue;
                }
                if ("tool".equals(m.role())) {
                    ObjectNode toolMsg = arr.addObject();
                    toolMsg.put("role", "user");
                    ArrayNode parts = toolMsg.putArray("content");
                    ObjectNode result = parts.addObject();
                    result.put("type", "tool_result");
                    result.put("tool_use_id", m.toolCallId() == null ? "" : m.toolCallId());
                    result.put("content", m.content() == null ? "" : m.content());
                    continue;
                }
                String role = "assistant".equals(m.role()) ? "assistant" : "user";
                ObjectNode node = arr.addObject();
                node.put("role", role);
                boolean hasToolCalls = m.toolCalls() != null && !m.toolCalls().isEmpty();
                boolean hasImages = "user".equals(role) && m.images() != null && !m.images().isEmpty();
                if (!hasToolCalls && !hasImages) {
                    node.put("content", m.content() == null ? "" : m.content());
                    continue;
                }
                ArrayNode parts = node.putArray("content");
                if (m.content() != null && !m.content().isBlank()) {
                    ObjectNode text = parts.addObject();
                    text.put("type", "text");
                    text.put("text", m.content());
                }
                if (hasImages) {
                    for (String url : m.images()) {
                        parts.add(imagePart(url));
                    }
                }
                if (hasToolCalls) {
                    for (ToolCall tc : m.toolCalls()) {
                        ObjectNode use = parts.addObject();
                        use.put("type", "tool_use");
                        use.put("id", tc.id());
                        use.put("name", tc.name());
                        try {
                            use.set("input", MAPPER.readTree(tc.arguments() == null ? "{}" : tc.arguments()));
                        } catch (Exception e) {
                            use.set("input", MAPPER.createObjectNode());
                        }
                    }
                }
            }
        }
        // Anthropic 要求会话以 user 消息开始；只有 system 时补一条空 user 避免 400
        if (arr.isEmpty()) {
            ObjectNode placeholder = arr.addObject();
            placeholder.put("role", "user");
            placeholder.put("content", "");
        }
        if (system.length() > 0) {
            root.put("system", system.toString());
        }
        if (tools != null && !tools.isEmpty()) {
            ArrayNode toolArr = root.putArray("tools");
            for (ToolSpec spec : tools) {
                ObjectNode node = toolArr.addObject();
                node.put("name", spec.name());
                node.put("description", spec.description() == null ? "" : spec.description());
                JsonNode params = null;
                if (spec.parametersJson() != null) {
                    try {
                        params = MAPPER.readTree(spec.parametersJson());
                    } catch (Exception ignored) {
                        // 非法 schema 回退为空对象，避免整次请求失败
                    }
                }
                node.set("input_schema", params != null && params.isObject()
                        ? params : MAPPER.createObjectNode().put("type", "object"));
            }
        }
        return root;
    }

    /** 仅接受 data:image/...;base64,... 与 http(s) 地址，不把任意字符串拼进上游请求 */
    private ObjectNode imagePart(String url) {
        ObjectNode image = MAPPER.createObjectNode();
        image.put("type", "image");
        ObjectNode source = image.putObject("source");
        if (url.startsWith("data:image/") && url.contains(";base64,")) {
            int comma = url.indexOf(";base64,");
            String mediaType = url.substring("data:".length(), comma);
            source.put("type", "base64");
            source.put("media_type", mediaType);
            source.put("data", url.substring(comma + ";base64,".length()));
        } else if (url.startsWith("https://") || url.startsWith("http://")) {
            source.put("type", "url");
            source.put("url", url);
        } else {
            source.put("type", "url");
            source.put("url", "");
        }
        return image;
    }

    private StreamResult consumeSse(InputStream body, WaStreamListener listener) throws IOException {
        StringBuilder content = new StringBuilder();
        StringBuilder reasoning = new StringBuilder();
        Map<Integer, ToolCallBuilder> toolMap = new TreeMap<>();
        int promptTokens = 0;
        int completionTokens = 0;
        String finishReason = null;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(body, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (listener != null && listener.cancelled()) {
                    throw WaChatException.aborted();
                }
                String trimmed = line.trim();
                if (trimmed.isEmpty() || !trimmed.startsWith("data:")) {
                    continue;
                }
                String data = trimmed.substring(5).trim();
                if (data.isEmpty() || "[DONE]".equals(data)) {
                    continue;
                }
                JsonNode root;
                try {
                    root = MAPPER.readTree(data);
                } catch (Exception ignore) {
                    continue;
                }
                String eventType = root.path("type").asText("");
                switch (eventType) {
                    case "message_start": {
                        JsonNode usage = root.path("message").path("usage");
                        if (usage.isObject()) {
                            promptTokens = usage.path("input_tokens").asInt(promptTokens);
                        }
                        break;
                    }
                    case "content_block_start": {
                        JsonNode block = root.path("content_block");
                        if ("tool_use".equals(block.path("type").asText(""))) {
                            int idx = root.path("index").asInt(0);
                            ToolCallBuilder b = toolMap.computeIfAbsent(idx, k -> new ToolCallBuilder());
                            b.id = block.path("id").asText(null);
                            b.name.append(block.path("name").asText(""));
                        }
                        break;
                    }
                    case "content_block_delta": {
                        JsonNode delta = root.path("delta");
                        String deltaType = delta.path("type").asText("");
                        if ("text_delta".equals(deltaType)) {
                            String text = delta.path("text").asText(null);
                            if (text != null && !text.isEmpty()) {
                                content.append(text);
                                if (listener != null) {
                                    listener.onDelta(text);
                                }
                            }
                        } else if ("thinking_delta".equals(deltaType)) {
                            String text = delta.path("thinking").asText(null);
                            if (text != null && !text.isEmpty()) {
                                reasoning.append(text);
                                if (listener != null) {
                                    listener.onReasoning(text);
                                }
                            }
                        } else if ("input_json_delta".equals(deltaType)) {
                            int idx = root.path("index").asInt(0);
                            toolMap.computeIfAbsent(idx, k -> new ToolCallBuilder())
                                    .arguments.append(delta.path("partial_json").asText(""));
                        }
                        break;
                    }
                    case "message_delta": {
                        JsonNode usage = root.path("usage");
                        if (usage.isObject()) {
                            completionTokens = usage.path("output_tokens").asInt(completionTokens);
                        }
                        String reason = root.path("delta").path("stop_reason").asText(null);
                        if (reason != null && !reason.isBlank() && !"null".equals(reason)) {
                            finishReason = reason;
                        }
                        break;
                    }
                    case "message_stop": {
                        // 流正常结束；继续读完缓冲行以便释放底层连接
                        break;
                    }
                    case "error": {
                        String errorMsg = root.path("error").path("message").asText("上游返回错误");
                        throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR,
                                "模型服务返回错误：" + WaHttpSupport.truncate(WaHttpSupport.sanitizeMessage(errorMsg), 300));
                    }
                    default:
                        // ping 与未知事件忽略，保持前向兼容
                        break;
                }
            }
        }
        List<ToolCall> calls = new ArrayList<>();
        for (Map.Entry<Integer, ToolCallBuilder> e : toolMap.entrySet()) {
            ToolCallBuilder b = e.getValue();
            if (!b.name.isEmpty()) {
                String id = b.id == null || b.id.isBlank() ? "toolu_" + e.getKey() + "_" + content.length() : b.id;
                String args = b.arguments.length() == 0 ? "{}" : b.arguments.toString();
                calls.add(new ToolCall(id, b.name.toString(), args));
            }
        }
        WaUsage waUsage = (promptTokens > 0 || completionTokens > 0) ? new WaUsage(promptTokens, completionTokens)
                : WaUsage.UNKNOWN;
        if (listener != null) {
            listener.onUsage(waUsage);
            listener.onDone(finishReason == null ? (calls.isEmpty() ? "end_turn" : "tool_use") : finishReason);
        }
        Usage usage = new Usage(promptTokens, completionTokens);
        return new StreamResult(content.toString(), reasoning.toString(), calls, usage, finishReason);
    }

    private static long retryAfterMs(HttpResponse<?> response) {
        return response.headers().firstValue("Retry-After").map(value -> {
            try {
                long seconds = Long.parseLong(value.trim());
                return seconds > 0 ? seconds * 1000L : 0L;
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }).orElse(0L);
    }

    private static long seconds(long ms) {
        return Math.max(1L, ms / 1000L);
    }

    private static String safe(String msg) {
        return WaHttpSupport.truncate(WaHttpSupport.sanitizeMessage(msg), 200);
    }

    private static final class ToolCallBuilder {
        private String id;
        private final StringBuilder name = new StringBuilder();
        private final StringBuilder arguments = new StringBuilder();
    }
}
