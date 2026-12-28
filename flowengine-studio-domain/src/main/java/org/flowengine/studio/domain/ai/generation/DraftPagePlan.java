package org.flowengine.studio.domain.ai.generation;

import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.List;

/**
 * 新建页面/项目草稿中的单页计划（批量模块生成的每页节点与角色）。
 * 20261227-chenweihua STUDIO-AI-09 WP1
 */
public record DraftPagePlan(String key, String name, String role, List<AiGeneratedNode> nodes) {

    public DraftPagePlan {
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
    }
}
