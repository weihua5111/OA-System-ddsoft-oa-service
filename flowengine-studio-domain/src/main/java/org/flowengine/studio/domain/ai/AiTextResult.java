package org.flowengine.studio.domain.ai;

/**
 * 供应商生成的文本结果。
 *
 * 令牌统计可为空，因为部分兼容服务（尤其本地模型）不返回 usage 信息。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record AiTextResult(String text, Integer inputTokens, Integer outputTokens) {
    public AiTextResult {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("AI 未返回有效内容");
        }
    }
}
