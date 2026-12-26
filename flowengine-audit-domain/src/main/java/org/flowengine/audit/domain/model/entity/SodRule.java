package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * SoD 规则：互斥岗位组 / 权限对 / 风险等级 / 是否允许豁免。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SodRule extends AuditEntity {

    private String code;

    private String name;

    /** ROLE_GROUP 岗位组 / PRIV_PAIR 权限对 */
    private String ruleType;

    private String description;

    /** HIGH 高 / MEDIUM 中 / LOW 低 */
    private String riskLevel;

    /** 0 不允许豁免 / 1 允许豁免 */
    private Integer allowWaive;

    /** ENABLE 启用 / DISABLE 停用 */
    private String status;
}
