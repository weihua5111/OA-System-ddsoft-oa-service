package org.flowengine.audit.application.dto;

/**
 * 风险地图节点新增 / 修改入参。
 */
public record StdRiskMapCmd(
        String code,
        String name,
        String parentId,
        String sourceType,
        String sourceRaw,
        String bizNodeId,
        String description,
        String remark,
        Integer sort
) {
}
