package org.flowengine.studio.domain.ai;

/**
 * 可供 Studio 选择的模型摘要，不包含 API Key 或密文。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record AiProviderSummary(
        String id,
        String name,
        AiProviderType type,
        String model,
        boolean enabled
) {
    public AiProviderSummary {
        if (id == null || id.isBlank() || name == null || name.isBlank() || type == null
                || model == null || model.isBlank()) {
            throw new IllegalArgumentException("AI 模型摘要缺少必填字段");
        }
    }
}
