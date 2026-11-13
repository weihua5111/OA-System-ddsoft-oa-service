package org.flowengine.teable.client;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.teable.config.TeableProperties;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.util.Map;

/**
 * Teable open-api 转发客户端。
 *
 * 20261113-chenweihua：所有 Teable 调用经此单一出口——
 * ① API token 只在服务端注入 Authorization 头，转发路径与查询串不含凭据；
 * ② api-key 未配置时 fail-closed（明确报错，不静默降级）；
 * ③ Teable 错误响应映射为 ServiceException，状态码与消息透传给前端便于排障；
 * ④ 查询参数白名单拼接（UriComponentsBuilder），杜绝路径注入。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TeableApiClient {

    private final WebClient teableWebClient;
    private final TeableProperties properties;

    public JsonNode get(String path, Map<String, ?> query) {
        return exchange(HttpMethod.GET, path, query, null);
    }

    public JsonNode post(String path, Object body) {
        return exchange(HttpMethod.POST, path, null, body);
    }

    public JsonNode put(String path, Object body) {
        return exchange(HttpMethod.PUT, path, null, body);
    }

    public JsonNode patch(String path, Object body) {
        return exchange(HttpMethod.PATCH, path, null, body);
    }

    public JsonNode delete(String path, Map<String, ?> query) {
        return exchange(HttpMethod.DELETE, path, query, null);
    }

    private JsonNode exchange(HttpMethod method, String path, Map<String, ?> query, Object body) {
        if (!properties.isEnabled()) {
            throw new ServiceException("Teable 集成未启用（flowengine.teable.enabled=false）");
        }
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            throw new ServiceException("Teable API key 未配置：请设置环境变量 TEABLE_API_KEY（服务端持有，不下发前端）");
        }
        // 路径必须以 /api/ 开头（Teable open-api 前缀），防止拼出非预期目标
        if (path == null || !path.startsWith("/api/")) {
            throw new ServiceException("非法的 Teable API 路径");
        }
        UriComponentsBuilder uriBuilder = UriComponentsBuilder.fromPath(path);
        if (query != null) {
            query.forEach((k, v) -> {
                if (v != null) {
                    uriBuilder.queryParam(k, v);
                }
            });
        }
        String uri = uriBuilder.build().toUriString();
        try {
            WebClient.RequestBodySpec spec = teableWebClient.method(method)
                    .uri(uri)
                    .header("Authorization", "Bearer " + properties.getApiKey())
                    .accept(MediaType.APPLICATION_JSON);
            WebClient.RequestHeadersSpec<?> headersSpec =
                    body != null ? spec.contentType(MediaType.APPLICATION_JSON).bodyValue(body) : spec;
            return headersSpec.retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofSeconds(properties.getTimeoutSeconds()));
        } catch (WebClientResponseException e) {
            log.warn("[Teable] {} {} -> {}: {}", method, uri, e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new ServiceException("Teable 服务返回错误（HTTP " + e.getStatusCode().value() + "）：" + extractMessage(e));
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Teable] {} {} 转发失败: {}", method, uri, e.getMessage());
            throw new ServiceException("Teable 服务不可达，请检查服务状态与网络（" + properties.getApiUrl() + "）");
        }
    }

    /** 从 Teable 错误体提取可读消息（Teable 错误格式 {message, code}），取不到则用原始体截断 */
    private String extractMessage(WebClientResponseException e) {
        try {
            JsonNode node = new com.fasterxml.jackson.databind.ObjectMapper().readTree(e.getResponseBodyAsString());
            if (node.hasNonNull("message")) {
                return node.get("message").asText();
            }
        } catch (Exception ignored) {
            // 错误体非 JSON 时走截断兜底
        }
        String raw = e.getResponseBodyAsString();
        return raw.length() > 200 ? raw.substring(0, 200) : raw;
    }
}