package org.flowengine.studio.domain.ai;

import java.util.List;

/**
 * Studio AI 结构化生成结果。
 *
 * UI 任务只返回受约束的节点集合，文案任务只返回候选集合；两者不会混用，避免前端按字段猜测结果类型。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record AiGenerationResult(
        AiTaskType taskType,
        AiUiGenerationMode uiMode,
        List<AiGeneratedNode> nodes,
        List<AiCopyCandidate> copyCandidates
) {
    public AiGenerationResult {
        if (taskType == null) {
            throw new IllegalArgumentException("AI 结果缺少任务类型");
        }
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
        copyCandidates = copyCandidates == null ? List.of() : List.copyOf(copyCandidates);
        if (taskType == AiTaskType.UI_GENERATION && (uiMode == null || nodes.isEmpty() || !copyCandidates.isEmpty())) {
            throw new IllegalArgumentException("UI 生成结果结构无效");
        }
        if (taskType == AiTaskType.COPYWRITING && (uiMode != null || nodes.size() > 0 || copyCandidates.isEmpty())) {
            throw new IllegalArgumentException("文案生成结果结构无效");
        }
    }
}
