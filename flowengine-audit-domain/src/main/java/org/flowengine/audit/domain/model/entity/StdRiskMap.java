package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 四级风险地图节点（风险树 + 风险来源 + 业务落点 + 统一风险库回填）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class StdRiskMap extends AuditEntity {

    private String code;

    private String name;

    private String parentId;

    private String path;

    private Integer level;

    /** POLICY / DIVISION / DEFECT / HANDBOOK / RISK_LIST / UNIT_SUPPLEMENT / OTHER */
    private String sourceType;

    private String sourceRaw;

    private String bizNodeId;

    private String description;

    private String riskId;

    /** DRAFT / ACTIVE / OBSOLETE */
    private String status;

    private Integer sort;

    private String remark;
}
