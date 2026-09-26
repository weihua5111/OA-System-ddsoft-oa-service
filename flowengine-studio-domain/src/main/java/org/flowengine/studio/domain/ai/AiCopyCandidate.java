package org.flowengine.studio.domain.ai;

/**
 * 文案生成候选。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record AiCopyCandidate(String text, String rationale) {
    public AiCopyCandidate {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("AI 文案候选不能为空");
        }
        rationale = rationale == null ? "" : rationale;
    }
}
