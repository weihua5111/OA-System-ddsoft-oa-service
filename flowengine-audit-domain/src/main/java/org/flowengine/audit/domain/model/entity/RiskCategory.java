package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 风险分类框架节点（树形，path 为 /id/id 形式的具体路径，level 从 1 起）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class RiskCategory extends AuditEntity {

    private String code;

    private String name;

    /** 战略 STRATEGY / 财务 FINANCE / 运营 OPERATION / 法律合规 COMPLIANCE / 信息科技 IT / 舞弊 FRAUD / 廉洁 INTEGRITY */
    private String dimension;

    private String parentId;

    private String path;

    private Integer level;

    private Integer sort;

    /** ENABLE / DISABLE */
    private String status;

    private String remark;

    private String dimensionName;
}