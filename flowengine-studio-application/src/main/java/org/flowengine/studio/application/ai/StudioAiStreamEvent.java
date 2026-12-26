package org.flowengine.studio.application.ai;

import org.flowengine.studio.domain.ai.AiGenerationResult;

/**
 * Studio AI SSE 事件载体。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record StudioAiStreamEvent(
        String type,
        String stage,
        String message,
        String delta,
        AiGenerationResult result,
        String draftId,
        String preview
) {
    public static StudioAiStreamEvent stage(String stage, String message) {
        return new StudioAiStreamEvent("stage", stage, message, null, null, null, null);
    }

    public static StudioAiStreamEvent delta(String delta) {
        return new StudioAiStreamEvent("delta", null, null, delta, null, null, null);
    }

    public static StudioAiStreamEvent result(AiGenerationResult result) {
        return new StudioAiStreamEvent("result", "done", null, null, result, null, null);
    }

    public static StudioAiStreamEvent draft(String draftId, String previewJson) {
        return new StudioAiStreamEvent("draft", "preview", "已生成差异预览，等待人工确认", null, null,
                draftId, previewJson);
    }

    public static StudioAiStreamEvent error(String message) {
        return new StudioAiStreamEvent("error", "failed", message, null, null, null, null);
    }
}
