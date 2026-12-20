package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 预算；占用金额单独累计，追加明细时校验不超总额；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetMfgBudget extends AssetBaseEntity {

    private String budgetCode;
    private String budgetName;
    private Integer fiscalYear;
    private BigDecimal totalAmount;
    private BigDecimal usedAmount;
    private String status;
}
