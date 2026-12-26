package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 制度—流程关联（多对多）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PolicyProcess extends AuditEntity {

    private String policyId;

    private String processId;

    private String processCode;

    private String processName;

    private Integer sort;
}
