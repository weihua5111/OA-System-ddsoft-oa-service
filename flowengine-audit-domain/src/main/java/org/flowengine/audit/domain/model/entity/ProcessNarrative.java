package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 流程叙述：叙述 / 风险点 / 控制点，并映射到 audit_risk、audit_control（链条联动视图取数依据）。
 * riskIds/controlIds 为逗号分隔的主键串，名称为快照冗余。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProcessNarrative extends AuditEntity {

    private String processId;

    private Integer seq;

    private String narrative;

    private String riskPoints;

    private String controlPoints;

    private String riskIds;

    private String controlIds;

    private String riskNames;

    private String controlNames;
}
