package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 编码规则（全局单例）。20261219-chenweihua：段序列用 text JSON，
 * 改规则只影响新生成的编码，已生成编码永久保留。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CodeRule extends AssetBaseEntity {

    private String ruleCode;
    private String ruleName;
    private String segments;
    private String status = "0";
    private String remark;
}
