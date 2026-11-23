package org.flowengine.workai.infrastructure.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.domain.model.WaChatMessage;
import org.flowengine.workai.domain.model.WaProviderConfig;
import org.flowengine.workai.domain.model.WaUsage;
import org.flowengine.workai.domain.port.WaChatProvider;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.flowengine.workai.infrastructure.support.WaHttpSupport;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * OpenAI Chat Completions 兼容适配器（阿里云 compatible-mode / 方舟 / Kimi / GLM / 自建 vLLM 通用）。
 *
 * <p><b>与 studio 版本的关键差别</b>：studio 的适配器把消息固定拼成 system+user 两条，
 * 这里直接透传完整消息数组 —— 多轮上下文是 WorkAi 的基本要求，追问时不能丢上一轮。
 *
 * <p>流式解析只认 {@code data:} 前缀行：兼容网关通常还会插入 {@code event:}/{@code :} 注释行，
 * 一律忽略；{@code [DONE]} 视为流正常结束。
 */
@Slf4j
@Component
public class WaOpenAiCompatibleChatProvider implements WaChatProvider {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 连接超时固定 15 秒：这是 TCP/TLS 建连，不含模型推理时间；推理时间由每请求 timeout 控制 */
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private static final String SSE_DATA_PREFIX = "data:";
    private static final String SSE_DONE = "[DONE]";

    @Override
    public void stream(WaProviderConfig config, List<WaChatMessage> messages, int maxOutputTokens,
                       WaStreamListener listener) {
        String baseUrl = WaHttpSupport.normalizeBaseUrl(config.baseUrl());
        if (!WaHttpSupport.isValidHttpUrl(baseUrl)) {
            throw new WaChatException(WaErrorCode.AI_PROVIDER_UNCONFIGURED,
                    "模型地址不是合法的 http(s) 地址，请检查 base-url 配置");
        }
        String url = baseUrl + "/chat/completions";
        long timeoutSeconds = config.timeoutSeconds() > 0 ? config.timeoutSeconds() : 120L;

        HttpRequest request = buildRequest(url, config, messages, maxOutputTokens, timeoutSeconds);
        HttpResponse<InputStream> response;
        try {
            response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (java.net.http.HttpTimeoutException e) {
            throw new WaChatException(WaErrorCode.AI_TIMEOUT, "模型响应超时（" + timeoutSeconds + " 秒）", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new WaChatException(WaErrorCode.AI_ABORTED, "模型调用被中断", e);
        } catch (IOException e) {
            throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR,
                    "连接模型服务失败：" + WaHttpSupport.sanitizeMessage(e.getMessage()), e);
        }

        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            String errorBody = WaHttpSupport.readBodyLimited(response.body(), 2048);
            log.warn("[WorkAi] 上游返回 {}，body={}", status, WaHttpSupport.truncate(errorBody, 200));
            // 回给前端的文案要过一遍消毒：上游 4xx 有时会回显请求头，原样带出去等于把 Key 送到浏览器
            throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR,
                    "模型服务返回 " + status + "：" + WaHttpSupport.sanitizeMessage(errorBody));
        }

        consumeStream(response.body(), listener);
    }

    private HttpRequest buildRequest(String url, WaProviderConfig config, List<WaChatMessage> messages,
                                     int maxOutputTokens, long timeoutSeconds) {
        ObjectNode body = MAPPER.createObjectNode();
        body.put("model", config.modelKey());
        body.put("stream", true);
        // 输出上限为 0 表示「不限制」，此时不传该字段，交给上游默认
        if (maxOutputTokens > 0) {
            body.put("max_tokens", maxOutputTokens);
        }
        ArrayNode wireMessages = body.putArray("messages");
        for (WaChatMessage message : messages) {
            ObjectNode node = wireMessages.addObject();
            node.put("role", message.role().wireName());
            node.put("content", message.content());
        }
        String payload;
        try {
            payload = MAPPER.writeValueAsString(body);
        } catch (IOException e) {
            throw new WaChatException(WaErrorCode.AI_INTERNAL_ERROR, "请求体序列化失败", e);
        }
        return HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .header("Authorization", "Bearer " + config.apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();
    }

    private void consumeStream(InputStream body, WaStreamListener listener) {
        WaUsage usage = WaUsage.UNKNOWN;
        String finishReason = "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(body, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                // 浏览器/网关断开后必须尽早停：否则模型继续推理、token 继续计费
                if (listener.cancelled()) {
                    throw WaChatException.aborted();
                }
                if (line.isBlank() || !line.startsWith(SSE_DATA_PREFIX)) {
                    continue;
                }
                String data = line.substring(SSE_DATA_PREFIX.length()).trim();
                if (data.isEmpty()) {
                    continue;
                }
                if (SSE_DONE.equals(data)) {
                    break;
                }
                JsonNode root;
                try {
                    root = MAPPER.readTree(data);
                } catch (IOException e) {
                    // 单帧坏掉不应整轮失败：跳过并继续读下一帧
                    log.debug("[WorkAi] 跳过无法解析的流帧: {}", WaHttpSupport.truncate(data, 120));
                    continue;
                }
                JsonNode usageNode = root.path("usage");
                if (!usageNode.isMissingNode() && !usageNode.isNull()) {
                    usage = new WaUsage(usageNode.path("prompt_tokens").asInt(0),
                            usageNode.path("completion_tokens").asInt(0));
                }
                JsonNode choices = root.path("choices");
                if (!choices.isArray() || choices.isEmpty()) {
                    continue;
                }
                JsonNode choice = choices.get(0);
                JsonNode delta = choice.path("delta");
                String content = delta.path("content").asText("");
                if (!content.isEmpty()) {
                    listener.onDelta(content);
                }
                String reasoning = delta.path("reasoning_content").asText("");
                if (!reasoning.isEmpty()) {
                    listener.onReasoning(reasoning);
                }
                String finish = choice.path("finish_reason").asText("");
                if (!finish.isBlank()) {
                    finishReason = finish;
                }
            }
        } catch (WaChatException e) {
            throw e;
        } catch (IOException e) {
            throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR,
                    "读取模型流失败：" + WaHttpSupport.sanitizeMessage(e.getMessage()), e);
        }
        listener.onUsage(usage);
        listener.onDone(finishReason);
    }
}
