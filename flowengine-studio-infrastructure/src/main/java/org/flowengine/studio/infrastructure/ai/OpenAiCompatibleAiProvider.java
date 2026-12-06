package org.flowengine.studio.infrastructure.ai;

import org.flowengine.studio.domain.ai.AiHttpSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.HttpBodyUtils;
import org.flowengine.studio.domain.ai.AiProvider;
import org.flowengine.studio.domain.ai.AiProviderConfig;
import org.flowengine.studio.domain.ai.AiProviderException;
import org.flowengine.studio.domain.ai.AiProviderType;
import org.flowengine.studio.domain.ai.AiTextChunk;
import org.flowengine.studio.domain.ai.AiTextRequest;
import org.flowengine.studio.domain.ai.AiTextResult;
import org.flowengine.studio.domain.ai.AiTextStreamListener;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * OpenAI Chat Completions 兼容适配器（含 GPT / Ollama / 本地兼容服务）。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Slf4j
@Component
public class OpenAiCompatibleAiProvider implements AiProvider {

    private static final String DEFAULT_BASE = "https://api.openai.com/v1";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Override
    public AiProviderType type() {
        return AiProviderType.OPENAI_COMPATIBLE;
    }

    @Override
    public AiTextResult generate(AiProviderConfig config, AiTextRequest request) {
        StringBuilder full = new StringBuilder();
        stream(config, request, chunk -> {
            if (!chunk.text().isEmpty()) {
                full.append(chunk.text());
            }
        });
        return new AiTextResult(full.toString(), null, null);
    }

    @Override
    public void stream(AiProviderConfig config, AiTextRequest request, AiTextStreamListener listener) {
        AtomicBoolean completed = new AtomicBoolean(false);
        try {
            ObjectNode body = MAPPER.createObjectNode();
            body.put("model", config.model());
            body.put("stream", true);
            body.put("max_tokens", request.maxOutputTokens());
            ArrayNode messages = body.putArray("messages");
            messages.addObject().put("role", "system").put("content", request.systemPrompt());
            messages.addObject().put("role", "user").put("content", request.userPrompt());

            String url = AiHttpSupport.normalizeBaseUrl(config.baseUrl(), DEFAULT_BASE) + "/chat/completions";
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(config.timeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .header("Accept", "text/event-stream")
                    .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body)));
            if (config.apiKey() != null && !config.apiKey().isBlank()) {
                builder.header("Authorization", "Bearer " + config.apiKey());
            }

            HttpResponse<InputStream> response = CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String errBody = HttpBodyUtils.readLimited(response.body(), 2048, StandardCharsets.UTF_8);
                throw AiHttpSupport.fail("OpenAI 兼容服务返回 " + response.statusCode() + ": " + AiHttpSupport.truncate(errBody, 180));
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank()) {
                        continue;
                    }
                    if (!line.startsWith("data:")) {
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if ("[DONE]".equals(data)) {
                        if (completed.compareAndSet(false, true)) {
                            listener.onChunk(new AiTextChunk("", true));
                        }
                        return;
                    }
                    JsonNode root = MAPPER.readTree(data);
                    JsonNode choices = root.path("choices");
                    if (!choices.isArray() || choices.isEmpty()) {
                        continue;
                    }
                    JsonNode delta = choices.get(0).path("delta");
                    String content = delta.path("content").asText("");
                    if (!content.isEmpty()) {
                        listener.onChunk(new AiTextChunk(content, false));
                    }
                    String finish = choices.get(0).path("finish_reason").asText("");
                    if (!finish.isBlank() && completed.compareAndSet(false, true)) {
                        listener.onChunk(new AiTextChunk("", true));
                    }
                }
            }
            if (completed.compareAndSet(false, true)) {
                listener.onChunk(new AiTextChunk("", true));
            }
        } catch (AiProviderException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw AiHttpSupport.fail("AI 请求已取消", e);
        } catch (Exception e) {
            log.warn("[StudioAI] OpenAI 兼容调用失败: {}", AiHttpSupport.sanitizeMessage(e.getMessage()));
            throw AiHttpSupport.fail("OpenAI 兼容调用失败: " + e.getMessage(), e);
        }
    }
}
