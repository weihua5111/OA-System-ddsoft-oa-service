package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioAiDraftPO;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** StudioAiDraft 领域实体 ↔ 持久化对象转换器。 */
public final class StudioAiDraftConverter {

    private StudioAiDraftConverter() {
    }

    public static StudioAiDraft toDomain(StudioAiDraftPO po) {
        if (po == null) {
            return null;
        }
        return new StudioAiDraft()
                .setId(po.getId())
                .setProjectId(po.getProjectId())
                .setPageId(po.getPageId())
                .setTargetType(po.getTargetType())
                .setTaskType(po.getTaskType())
                .setUiMode(po.getUiMode())
                .setProviderId(po.getProviderId())
                .setPrompt(po.getPrompt())
                .setBaseRevision(po.getBaseRevision())
                .setStatus(po.getStatus())
                .setResultJson(po.getResultJson())
                .setPreviewJson(po.getPreviewJson())
                .setAppliedRevision(po.getAppliedRevision())
                .setRollbackVersionId(po.getRollbackVersionId())
                .setAppliedVersionId(po.getAppliedVersionId())
                .setVersion(po.getVersion())
                .setCreatedBy(po.getCreatedBy())
                .setCreateTime(po.getCreateTime())
                .setUpdateTime(po.getUpdateTime());
    }

    public static StudioAiDraftPO toPO(StudioAiDraft entity) {
        if (entity == null) {
            return null;
        }
        return new StudioAiDraftPO()
                .setId(entity.getId())
                .setProjectId(entity.getProjectId())
                .setPageId(entity.getPageId())
                .setTargetType(entity.getTargetType())
                .setTaskType(entity.getTaskType())
                .setUiMode(entity.getUiMode())
                .setProviderId(entity.getProviderId())
                .setPrompt(entity.getPrompt())
                .setBaseRevision(entity.getBaseRevision())
                .setStatus(entity.getStatus())
                .setResultJson(entity.getResultJson())
                .setPreviewJson(entity.getPreviewJson())
                .setAppliedRevision(entity.getAppliedRevision())
                .setRollbackVersionId(entity.getRollbackVersionId())
                .setAppliedVersionId(entity.getAppliedVersionId())
                .setVersion(entity.getVersion())
                .setCreatedBy(entity.getCreatedBy())
                .setCreateTime(entity.getCreateTime())
                .setUpdateTime(entity.getUpdateTime());
    }

    public static List<StudioAiDraft> toDomainList(List<StudioAiDraftPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioAiDraftConverter::toDomain)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }
}