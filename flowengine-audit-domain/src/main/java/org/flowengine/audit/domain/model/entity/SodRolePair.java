package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 互斥岗位组 / 权限对：规则下的两两互斥组合。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SodRolePair extends AuditEntity {

    private String ruleId;

    /** ROLE 岗位 / PRIV 权限 */
    private String pairType;

    private String roleA;

    private String roleB;

    private String privA;

    private String privB;

    private String description;

    private Integer sort;
}
