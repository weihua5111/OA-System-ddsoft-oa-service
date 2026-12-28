package org.flowengine.studio.application.ai.context;

import java.util.List;

/**
 * Block 模板库摘要（只读）：id / 名称 / 说明 / 分类 / 依赖组件类型 / AI 适用场景与提示。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
public record BlockSummary(
        String id,
        String name,
        String description,
        String category,
        List<String> dependencies,
        String whenToUse,
        String promptHint
) {
    public BlockSummary {
        id = id == null ? "" : id.trim();
        name = name == null ? "" : name.trim();
        description = description == null ? "" : description.trim();
        category = category == null ? "" : category.trim();
        dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
        whenToUse = whenToUse == null ? "" : whenToUse.trim();
        promptHint = promptHint == null ? "" : promptHint.trim();
    }
}
