package org.flowengine.audit.application.dto;

/**
 * 风险分类新增/修改入参。非根节点的 dimension 忽略并继承父节点。
 */
public record RiskCategoryCmd(
        String code,
        String name,
        String dimension,
        String parentId,
        Integer sort,
        String remark
) {
}