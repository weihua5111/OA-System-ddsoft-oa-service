package org.flowengine.studio.application.ai.generation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 生成结果与页面现有节点的差异摘要（diff 事件载荷 + run 结果摘要复用）。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public record GenerationDiff(
        List<String> added,
        List<String> updated,
        List<String> removed,
        Map<String, Object> summary
) {

    public GenerationDiff {
        added = added == null ? List.of() : List.copyOf(added);
        updated = updated == null ? List.of() : List.copyOf(updated);
        removed = removed == null ? List.of() : List.copyOf(removed);
        summary = summary == null ? Map.of() : java.util.Collections.unmodifiableMap(new LinkedHashMap<>(summary));
    }

    /** diff 事件载荷：固定四键 added / updated / removed / summary。 */
    public Map<String, Object> toPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("added", added);
        payload.put("updated", updated);
        payload.put("removed", removed);
        payload.put("summary", summary);
        return payload;
    }
}
