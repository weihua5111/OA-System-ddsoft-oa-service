package org.flowengine.studio.domain.ai;

/**
 * 发给模型供应商的统一文本请求。
 *
 * 具体协议的 headers、请求体和响应解析由基础设施适配器负责，领域层不依赖厂商 SDK。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record AiTextRequest(
        AiTaskType taskType,
        String systemPrompt,
        String userPrompt,
        int maxOutputTokens
) {
    public AiTextRequest {
        if (taskType == null || systemPrompt == null || userPrompt == null) {
            throw new IllegalArgumentException("AI 请求内容不能为空");
        }
        if (userPrompt.isBlank() || userPrompt.length() > 20000) {
            throw new IllegalArgumentException("AI 用户需求不能为空且不能超过 20000 个字符");
        }
        if (maxOutputTokens < 128 || maxOutputTokens > 32768) {
            throw new IllegalArgumentException("AI 最大输出必须在 128 至 32768 之间");
        }
    }
}
