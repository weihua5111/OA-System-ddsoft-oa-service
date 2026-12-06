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
 * Anthropic Messages API 适配器。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Slf4j
@Component
public class AnthropicAiProvider implements AiProvider {

    private static final String DEFAULT_BASE = "https://api.anthropic.com";
    private static final String ANTHROPIC_VERSION = "2023-06-01";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Override
    public AiProviderType type() {
        return AiProviderType.ANTHROPIC;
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
        if (config.apiKey() == null || config.apiKey().isBlank()) {
            throw AiHttpSupport.fail("Anthropic 需要配置 API Key");
        }
        AtomicBoolean completed = new AtomicBoolean(false);
        try {
            ObjectNode body = MAPPER.createObjectNode();
            body.put("model", config.model());
            body.put("max_tokens", request.maxOutputTokens());
            body.put("stream", true);
            body.put("system", request.systemPrompt());
            ArrayNode messages = body.putArray("messages");
            messages.addObject().put("role", "user").put("content", request.userPrompt());

            String url = AiHttpSupport.normalizeBaseUrl(config.baseUrl(), DEFAULT_BASE) + "/v1/messages";
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(config.timeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .header("Accept", "text/event-stream")
                    .header("x-api-key", config.apiKey())
                    .header("anthropic-version", ANTHROPIC_VERSION)
                    .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body)))
                    .build();

            HttpResponse<InputStream> response = CLIENT.send(httpRequest, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String errBody = HttpBodyUtils.readLimited(response.body(), 2048, StandardCharsets.UTF_8);
                throw AiHttpSupport.fail("Anthropic 返回 " + response.statusCode() + ": " + AiHttpSupport.truncate(errBody, 180));
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank() || !line.startsWith("data:")) {
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if (data.isEmpty()) {
                        continue;
                    }
                    JsonNode root = MAPPER.readTree(data);
                    String type = root.path("type").asText("");
                    if ("content_block_delta".equals(type)) {
                        String text = root.path("delta").path("text").asText("");
                        if (!text.isEmpty()) {
                            listener.onChunk(new AiTextChunk(text, false));
                        }
                    } else if ("message_stop".equals(type) && completed.compareAndSet(false, true)) {
                        listener.onChunk(new AiTextChunk("", true));
                        return;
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
            log.warn("[StudioAI] Anthropic 调用失败: {}", AiHttpSupport.sanitizeMessage(e.getMessage()));
            throw AiHttpSupport.fail("Anthropic 调用失败: " + e.getMessage(), e);
        }
    }
}
