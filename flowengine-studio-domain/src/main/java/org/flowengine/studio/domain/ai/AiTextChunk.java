package org.flowengine.studio.domain.ai;

/**
 * Provider 流式输出片段。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record AiTextChunk(String text, boolean completed) {
    public AiTextChunk {
        if (text == null) {
            throw new IllegalArgumentException("AI 输出片段不能为空");
        }
    }
}
