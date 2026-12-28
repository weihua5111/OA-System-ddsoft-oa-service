package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;

/**
 * 生成 run 结果（编排器返回值；同时供 v1 兼容投影与控制器收尾使用）。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public record GenerationRunResult(
        String runId,
        GenerationStatus status,
        String errorCode,
        Long draftId,
        Long pageId,
        Long projectId,
        String previewJson,
        AiGenerationResult result,
        GenerationDiff diff,
        StudioAiGeneration run
) {

    public boolean succeeded() {
        return status == GenerationStatus.SUCCEEDED;
    }
}
