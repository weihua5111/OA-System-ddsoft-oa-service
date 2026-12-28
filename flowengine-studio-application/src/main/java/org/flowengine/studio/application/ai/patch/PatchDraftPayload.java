package org.flowengine.studio.application.ai.patch;

import java.util.List;
import java.util.Map;

/**
 * 多轮元素级编辑草稿载荷（由 {@link StudioPatchEngine} 产出，交
 * StudioAiDraftApplicationService#createPatchDraft 落草稿预览）。
 * upserts 只含发生变更/新增的完整画布节点；deletes 为被级联删除的节点 id。
 * 20261227-chenweihua STUDIO-AI-10
 */
public record PatchDraftPayload(
        List<Map<String, Object>> upserts,
        List<String> deletes,
        List<Map<String, Object>> changes,
        List<String> appliedOps,
        int added,
        int updated,
        int removed,
        int nodeCount
) {
    public PatchDraftPayload {
        upserts = upserts == null ? List.of() : List.copyOf(upserts);
        deletes = deletes == null ? List.of() : List.copyOf(deletes);
        changes = changes == null ? List.of() : List.copyOf(changes);
        appliedOps = appliedOps == null ? List.of() : List.copyOf(appliedOps);
    }
}
