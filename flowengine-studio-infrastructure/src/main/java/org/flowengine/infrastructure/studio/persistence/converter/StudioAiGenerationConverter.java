package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioAiGenerationPO;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * StudioAiGeneration 领域实体 ↔ 持久化对象转换器（字段一一对应，不注入默认值）。
 * 20261227-chenweihua STUDIO-AI-08 WP2
 */
public final class StudioAiGenerationConverter {

    private StudioAiGenerationConverter() {
    }

    public static StudioAiGeneration toDomain(StudioAiGenerationPO po) {
        if (po == null) {
            return null;
        }
        return new StudioAiGeneration()
                .setId(po.getId())
                .setRunId(po.getRunId())
                .setProjectId(po.getProjectId())
                .setPageId(po.getPageId())
                .setDraftId(po.getDraftId())
                .setSessionId(po.getSessionId())
                .setWorkaiRunId(po.getWorkaiRunId())
                .setUserId(po.getUserId())
                .setIntent(po.getIntent())
                .setStatus(po.getStatus())
                .setModelKey(po.getModelKey())
                .setReferenceType(po.getReferenceType())
                .setReferenceRef(po.getReferenceRef())
                .setFidelityJson(po.getFidelityJson())
                .setPromptTokens(po.getPromptTokens())
                .setCompletionTokens(po.getCompletionTokens())
                .setLatencyMs(po.getLatencyMs())
                .setRepairCount(po.getRepairCount())
                .setErrorCode(po.getErrorCode())
                .setRequestSummaryJson(po.getRequestSummaryJson())
                .setResultSummaryJson(po.getResultSummaryJson())
                .setCreatedBy(po.getCreatedBy())
                .setCreateTime(po.getCreateTime())
                .setUpdateTime(po.getUpdateTime())
                .setDelFlag(po.getDelFlag());
    }

    public static StudioAiGenerationPO toPO(StudioAiGeneration entity) {
        if (entity == null) {
            return null;
        }
        return new StudioAiGenerationPO()
                .setId(entity.getId())
                .setRunId(entity.getRunId())
                .setProjectId(entity.getProjectId())
                .setPageId(entity.getPageId())
                .setDraftId(entity.getDraftId())
                .setSessionId(entity.getSessionId())
                .setWorkaiRunId(entity.getWorkaiRunId())
                .setUserId(entity.getUserId())
                .setIntent(entity.getIntent())
                .setStatus(entity.getStatus())
                .setModelKey(entity.getModelKey())
                .setReferenceType(entity.getReferenceType())
                .setReferenceRef(entity.getReferenceRef())
                .setFidelityJson(entity.getFidelityJson())
                .setPromptTokens(entity.getPromptTokens())
                .setCompletionTokens(entity.getCompletionTokens())
                .setLatencyMs(entity.getLatencyMs())
                .setRepairCount(entity.getRepairCount())
                .setErrorCode(entity.getErrorCode())
                .setRequestSummaryJson(entity.getRequestSummaryJson())
                .setResultSummaryJson(entity.getResultSummaryJson())
                .setCreatedBy(entity.getCreatedBy())
                .setCreateTime(entity.getCreateTime())
                .setUpdateTime(entity.getUpdateTime())
                .setDelFlag(entity.getDelFlag());
    }

    public static List<StudioAiGeneration> toDomainList(List<StudioAiGenerationPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioAiGenerationConverter::toDomain)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }
}
