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
 * OpenAI 兼容协议适配器（默认协议）：/chat/completions 流式（聚合 tool_calls 增量）与 /embeddings。
 *
 * <p>只做单次 HTTP 尝试并对外暴露清晰的可重试/不可重试分类；不读取任何全局状态，
 * 不记录请求头与密钥。连接超时由 HttpClient 建连参数控制，读超时由每个请求的
 * timeout 控制（两者分别来自 {@link WorkAiGatewayProperties} / 供应商配置）。
 */
@Component
public class OpenAiCompatibleProtocol implements LlmProtocol {

    public static final String TYPE = LlmProtocolRegistry.DEFAULT_PROTOCOL;

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String DONE = "[DONE]";

    private final HttpClient client;

    @Autowired
    public OpenAiCompatibleProtocol(WorkAiGatewayProperties props) {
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
        HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(request.baseUrl() + "/chat/completions"))
                .timeout(Duration.ofMillis(request.readTimeoutMs()))
                .header("Authorization", "Bearer " + request.apiKey())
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
            String message = upstreamErrorMessage(status, text);
            if (isRetryableStatus(status)) {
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
        ObjectNode payload = MAPPER.createObjectNode();
        payload.put("model", request.modelKey());
        ArrayNode arr = payload.putArray("input");
        inputs.forEach(arr::add);
        HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(request.baseUrl() + "/embeddings"))
                .timeout(Duration.ofMillis(request.readTimeoutMs()))
                .header("Authorization", "Bearer " + request.apiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString(), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response;
        try {
            response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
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
            String message = upstreamErrorMessage(status, response.body());
            if (isRetryableStatus(status)) {
                throw GatewayRetryableException.retryableStatus(status, message, retryAfterMs(response));
            }
            throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR, message);
        }
        try {
            JsonNode root = MAPPER.readTree(response.body());
            List<List<Float>> out = new ArrayList<>();
            for (JsonNode item : root.path("data")) {
                List<Float> vec = new ArrayList<>();
                for (JsonNode v : item.path("embedding")) {
                    vec.add((float) v.asDouble());
                }
                out.add(vec);
            }
            return out;
        } catch (Exception e) {
            throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR, "解析向量响应失败", e);
        }
    }

    private ObjectNode buildChatPayload(ProtocolRequest request, List<ChatMessage> messages, List<ToolSpec> tools,
                                        int maxTokens, Double temperature) {
        ObjectNode root = MAPPER.createObjectNode();
        root.put("model", request.modelKey());
        root.put("stream", true);
        if (maxTokens > 0) {
            root.put("max_tokens", maxTokens);
        }
        if (temperature != null) {
            root.put("temperature", Math.max(0.0, Math.min(2.0, temperature)));
        }
        applyResponseFormat(root, request);
        ObjectNode streamOptions = root.putObject("stream_options");
        streamOptions.put("include_usage", true);
        ArrayNode arr = root.putArray("messages");
        if (messages != null) {
            for (ChatMessage m : messages) {
                ObjectNode node = arr.addObject();
                node.put("role", m.role());
                boolean vision = "user".equals(m.role()) && m.images() != null && !m.images().isEmpty();
                if (vision) {
                    // 多模态消息：文本 + image_url（data URL 或公网地址）
                    ArrayNode parts = node.putArray("content");
                    if (m.content() != null && !m.content().isBlank()) {
                        ObjectNode textPart = parts.addObject();
                        textPart.put("type", "text");
                        textPart.put("text", m.content());
                    }
                    for (String url : m.images()) {
                        ObjectNode img = parts.addObject();
                        img.put("type", "image_url");
                        ObjectNode u = img.putObject("image_url");
                        u.put("url", url);
                    }
                } else if (m.content() != null) {
                    node.put("content", m.content());
                } else if (!"assistant".equals(m.role())) {
                    node.put("content", "");
                }
                if ("tool".equals(m.role())) {
                    node.put("tool_call_id", m.toolCallId() == null ? "" : m.toolCallId());
                }
                if (m.toolCalls() != null && !m.toolCalls().isEmpty()) {
                    ArrayNode tcs = node.putArray("tool_calls");
                    for (ToolCall tc : m.toolCalls()) {
                        ObjectNode t = tcs.addObject();
                        t.put("id", tc.id());
                        t.put("type", "function");
                        ObjectNode fn = t.putObject("function");
                        fn.put("name", tc.name());
                        fn.put("arguments", tc.arguments() == null ? "{}" : tc.arguments());
                    }
                }
            }
        }
        if (tools != null && !tools.isEmpty()) {
            ArrayNode toolArr = root.putArray("tools");
            for (ToolSpec spec : tools) {
                ObjectNode node = toolArr.addObject();
                node.put("type", "function");
                ObjectNode fn = node.putObject("function");
                fn.put("name", spec.name());
                fn.put("description", spec.description());
                try {
                    fn.set("parameters", MAPPER.readTree(spec.parametersJson()));
                } catch (Exception e) {
                    ObjectNode schema = fn.putObject("parameters");
                    schema.put("type", "object");
                }
            }
        }
        return root;
    }

    /**
     * 20261227-chenweihua：补齐 OpenAI 兼容 chat completions 的 response_format。
     * text（默认）不下发该字段，保证既有请求体完全不变；json_object 直接映射；
     * json_schema 需携带合法 JSON Schema 对象，缺失/非法一律明确报请求错误而不是静默降级。
     */
    private void applyResponseFormat(ObjectNode root, ProtocolRequest request) {
        String format = request.responseFormat();
        if (format == null || format.isBlank() || "text".equalsIgnoreCase(format)) {
            return;
        }
        if ("json_object".equalsIgnoreCase(format)) {
            root.putObject("response_format").put("type", "json_object");
            return;
        }
        if ("json_schema".equalsIgnoreCase(format)) {
            String schemaJson = request.responseSchema();
            if (schemaJson == null || schemaJson.isBlank()) {
                throw new WaChatException(WaErrorCode.AI_INVALID_REQUEST,
                        "responseFormat=json_schema 需要提供 responseSchema");
            }
            JsonNode schema;
            try {
                schema = MAPPER.readTree(schemaJson);
            } catch (Exception e) {
                throw new WaChatException(WaErrorCode.AI_INVALID_REQUEST,
                        "responseSchema 不是合法 JSON: " + safe(e.getMessage()));
            }
            if (schema == null || !schema.isObject()) {
                throw new WaChatException(WaErrorCode.AI_INVALID_REQUEST, "responseSchema 必须是 JSON Schema 对象");
            }
            ObjectNode responseFormat = root.putObject("response_format");
            responseFormat.put("type", "json_schema");
            ObjectNode jsonSchema = responseFormat.putObject("json_schema");
            jsonSchema.put("name", "response");
            jsonSchema.set("schema", schema);
            return;
        }
        throw new WaChatException(WaErrorCode.AI_INVALID_REQUEST, "不支持的 responseFormat: " + format);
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
                if (data.isEmpty()) {
                    continue;
                }
                if (DONE.equals(data)) {
                    break;
                }
                JsonNode root;
                try {
                    root = MAPPER.readTree(data);
                } catch (Exception ignore) {
                    continue;
                }
                JsonNode usage = root.path("usage");
                if (usage.isObject()) {
                    promptTokens = usage.path("prompt_tokens").asInt(promptTokens);
                    completionTokens = usage.path("completion_tokens").asInt(completionTokens);
                }
                JsonNode choice = root.path("choices").path(0);
                if (choice.isMissingNode() || choice.isNull()) {
                    continue;
                }
                String fr = choice.path("finish_reason").asText(null);
                if (fr != null && !fr.isBlank() && !"null".equals(fr)) {
                    finishReason = fr;
                }
                JsonNode delta = choice.path("delta");
                String reasoningDelta = delta.path("reasoning_content").asText(null);
                if (reasoningDelta == null) {
                    reasoningDelta = delta.path("reasoning").asText(null);
                }
                if (reasoningDelta != null && !reasoningDelta.isEmpty()) {
                    reasoning.append(reasoningDelta);
                    if (listener != null) {
                        listener.onReasoning(reasoningDelta);
                    }
                }
                String contentDelta = delta.path("content").asText(null);
                if (contentDelta != null && !contentDelta.isEmpty()) {
                    content.append(contentDelta);
                    if (listener != null) {
                        listener.onDelta(contentDelta);
                    }
                }
                JsonNode toolCalls = delta.path("tool_calls");
                if (toolCalls.isArray()) {
                    for (JsonNode tc : toolCalls) {
                        int idx = tc.path("index").asInt(0);
                        ToolCallBuilder b = toolMap.computeIfAbsent(idx, k -> new ToolCallBuilder());
                        String id = tc.path("id").asText(null);
                        if (id != null && !id.isBlank()) {
                            b.id = id;
                        }
                        JsonNode fn = tc.path("function");
                        String name = fn.path("name").asText(null);
                        if (name != null && !name.isBlank()) {
                            b.name.append(name);
                        }
                        String args = fn.path("arguments").asText(null);
                        if (args != null) {
                            b.arguments.append(args);
                        }
                    }
                }
            }
        }
        List<ToolCall> calls = new ArrayList<>();
        for (Map.Entry<Integer, ToolCallBuilder> e : toolMap.entrySet()) {
            ToolCallBuilder b = e.getValue();
            if (!b.name.isEmpty()) {
                String id = b.id == null || b.id.isBlank() ? "call_" + e.getKey() + "_" + content.length() : b.id;
                calls.add(new ToolCall(id, b.name.toString(), b.arguments.toString()));
            }
        }
        WaUsage waUsage = (promptTokens > 0 || completionTokens > 0) ? new WaUsage(promptTokens, completionTokens)
                : WaUsage.UNKNOWN;
        if (listener != null) {
            listener.onUsage(waUsage);
            listener.onDone(finishReason == null ? (calls.isEmpty() ? "stop" : "tool_calls") : finishReason);
        }
        Usage usage = new Usage(promptTokens, completionTokens);
        return new StreamResult(content.toString(), reasoning.toString(), calls, usage, finishReason);
    }

    /**
     * 统一提取上游错误信息：优先 OpenAI/兼容平台的 error.message 等常见字段；
     * 响应体为空时给出明确原因，避免出现「模型服务返回 500：未知错误」这类误导提示。
     */
    static String upstreamErrorMessage(int status, String rawBody) {
        String detail = extractUpstreamError(rawBody);
        if (detail.isEmpty()) {
            detail = "上游未返回错误详情";
        }
        return "模型服务返回 " + status + "：" + detail;
    }

    private static String extractUpstreamError(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) {
            return "";
        }
        String body = rawBody.trim();
        try {
            JsonNode root = MAPPER.readTree(body);
            if (root != null && root.isObject()) {
                JsonNode error = root.path("error");
                String msg = firstText(error.isObject() ? error.path("message") : error,
                        root.path("message"), root.path("msg"), root.path("error_msg"), root.path("detail"));
                if (!msg.isEmpty()) {
                    return WaHttpSupport.truncate(WaHttpSupport.sanitizeMessage(msg), 300);
                }
            }
        } catch (Exception ignore) {
            // 非 JSON 响应按纯文本清洗后返回
        }
        return WaHttpSupport.truncate(WaHttpSupport.sanitizeMessage(body), 300);
    }

    private static String firstText(JsonNode... nodes) {
        for (JsonNode node : nodes) {
            if (node != null && !node.isMissingNode() && !node.isNull()) {
                String text = node.asText("").trim();
                if (!text.isEmpty()) {
                    return text;
                }
            }
        }
        return "";
    }

    /** 仅 429 与 5xx 可重试；其余 4xx 属于请求/鉴权参数错误，重试只会放大问题 */
    static boolean isRetryableStatus(int status) {
        return status == 429 || status >= 500;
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
