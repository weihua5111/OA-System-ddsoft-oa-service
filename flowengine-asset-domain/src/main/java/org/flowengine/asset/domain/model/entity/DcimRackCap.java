package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** DCIM 机柜承重与功耗预算；预算与实占分离，正反面 U 位视图以 JSON 存；应用层按预算校验不超额；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimRackCap extends AssetBaseEntity {
    private String rackCode;
    private Integer uTotal;
    private Integer uUsed;
    private BigDecimal powerBudgetKw;
    private BigDecimal powerUsedKw;
    private BigDecimal weightLimitKg;
    private BigDecimal weightUsedKg;
    private String frontView;
    private String rearView;
}
