package org.flowengine.studio.domain.ai;

import java.util.Objects;

/**
 * Studio AI 用例请求，不暴露具体供应商协议。
 *
 * pageContext 与 selectionContext 只承载生成所需的最小摘要，空值统一归一为空对象文本。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record AiGenerationRequest(
        AiTaskType taskType,
        AiUiGenerationMode uiMode,
        String prompt,
        String pageContext,
        String selectionContext,
        int maxOutputTokens
) {
    public AiGenerationRequest {
        if (taskType == null || prompt == null || prompt.isBlank()) {
            throw new IllegalArgumentException("AI 生成任务和需求不能为空");
        }
        if (taskType == AiTaskType.UI_GENERATION && uiMode == null) {
            uiMode = AiUiGenerationMode.PAGE;
        }
        if (taskType == AiTaskType.COPYWRITING && uiMode != null) {
            throw new IllegalArgumentException("文案任务不能指定 UI 生成范围");
        }
        if (prompt.length() > 20000) {
            throw new IllegalArgumentException("AI 需求不能超过 20000 个字符");
        }
        if (maxOutputTokens < 128 || maxOutputTokens > 32768) {
            throw new IllegalArgumentException("AI 最大输出必须在 128 至 32768 之间");
        }
        pageContext = normalizeContext(pageContext);
        selectionContext = normalizeContext(selectionContext);
    }

    private static String normalizeContext(String value) {
        return Objects.requireNonNullElse(value, "{}");
    }
}
