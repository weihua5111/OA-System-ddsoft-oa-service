package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioAiSessionPO;
import org.flowengine.studio.domain.ai.session.StudioAiSession;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * StudioAiSession 领域实体 ↔ 持久化对象转换器（字段一一对应，不注入默认值）。
 * 20261227-chenweihua STUDIO-AI-10
 */
public final class StudioAiSessionConverter {

    private StudioAiSessionConverter() {
    }

    public static StudioAiSession toDomain(StudioAiSessionPO po) {
        if (po == null) {
            return null;
        }
        return new StudioAiSession()
                .setId(po.getId())
                .setSessionId(po.getSessionId())
                .setProjectId(po.getProjectId())
                .setPageId(po.getPageId())
                .setUserId(po.getUserId())
                .setTitle(po.getTitle())
                .setSelectedNodeIdsJson(po.getSelectedNodeIdsJson())
                .setSelectionJson(po.getSelectionJson())
                .setBaseRevision(po.getBaseRevision())
                .setLastDraftId(po.getLastDraftId())
                .setLastPatchJson(po.getLastPatchJson())
                .setHistoryJson(po.getHistoryJson())
                .setTurnCount(po.getTurnCount())
                .setStatus(po.getStatus())
                .setLastErrorCode(po.getLastErrorCode())
                .setCreatedBy(po.getCreatedBy())
                .setCreateTime(po.getCreateTime())
                .setUpdateTime(po.getUpdateTime())
                .setDelFlag(po.getDelFlag());
    }

    public static StudioAiSessionPO toPO(StudioAiSession entity) {
        if (entity == null) {
            return null;
        }
        return new StudioAiSessionPO()
                .setId(entity.getId())
                .setSessionId(entity.getSessionId())
                .setProjectId(entity.getProjectId())
                .setPageId(entity.getPageId())
                .setUserId(entity.getUserId())
                .setTitle(entity.getTitle())
                .setSelectedNodeIdsJson(entity.getSelectedNodeIdsJson())
                .setSelectionJson(entity.getSelectionJson())
                .setBaseRevision(entity.getBaseRevision())
                .setLastDraftId(entity.getLastDraftId())
                .setLastPatchJson(entity.getLastPatchJson())
                .setHistoryJson(entity.getHistoryJson())
                .setTurnCount(entity.getTurnCount())
                .setStatus(entity.getStatus())
                .setLastErrorCode(entity.getLastErrorCode())
                .setCreatedBy(entity.getCreatedBy())
                .setCreateTime(entity.getCreateTime())
                .setUpdateTime(entity.getUpdateTime())
                .setDelFlag(entity.getDelFlag());
    }

    public static List<StudioAiSession> toDomainList(List<StudioAiSessionPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        List<StudioAiSession> out = new ArrayList<>(list.size());
        for (StudioAiSessionPO po : list) {
            out.add(toDomain(po));
        }
        return out;
    }
}
