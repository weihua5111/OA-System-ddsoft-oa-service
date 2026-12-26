package org.flowengine.audit.application.dto;

/**
 * 风险库新增/修改入参（评分字段只在评估接口里变更，不在此处接收）。
 */
public record RiskCmd(
        String code,
        String name,
        String categoryId,
        String description,
        String cause,
        String consequence,
        String impactObject,
        Integer inherentLikelihood,
        Integer inherentImpact,
        Integer residualLikelihood,
        Integer residualImpact,
        String strategy,
        Integer isKey,
        String ownerId,
        String ownerName,
        String reviewCycle,
        String sourceType
) {
}