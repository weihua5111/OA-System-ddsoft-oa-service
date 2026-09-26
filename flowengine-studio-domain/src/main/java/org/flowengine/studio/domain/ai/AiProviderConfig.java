package org.flowengine.studio.domain.ai;

import java.util.Objects;

/**
 * AI 模型运行配置的领域值对象。
 *
 * API Key 只作为后端内部调用凭据存在，任何对外摘要都不得直接使用该字段。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record AiProviderConfig(
        String id,
        String name,
        AiProviderType type,
        String baseUrl,
        String model,
        String apiKey,
        boolean enabled,
        int timeoutSeconds,
        int maxOutputTokens,
        int maxConcurrent
) {
    public AiProviderConfig {
        if (isBlank(id) || isBlank(name) || type == null || isBlank(model)) {
            throw new IllegalArgumentException("AI 模型配置缺少必填字段");
        }
        if (timeoutSeconds < 5 || timeoutSeconds > 300) {
            throw new IllegalArgumentException("AI 请求超时必须在 5 至 300 秒之间");
        }
        if (maxOutputTokens < 128 || maxOutputTokens > 32768) {
            throw new IllegalArgumentException("AI 最大输出必须在 128 至 32768 之间");
        }
        if (maxConcurrent < 1 || maxConcurrent > 32) {
            throw new IllegalArgumentException("AI 并发数必须在 1 至 32 之间");
        }
        baseUrl = Objects.requireNonNullElse(baseUrl, "").trim();
        apiKey = Objects.requireNonNullElse(apiKey, "");
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
