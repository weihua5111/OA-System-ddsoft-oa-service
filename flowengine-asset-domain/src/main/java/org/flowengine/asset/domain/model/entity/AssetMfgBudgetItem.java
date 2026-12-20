package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 预算明细；append-only 语义，删除走逻辑删并回退占用；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetMfgBudgetItem extends AssetBaseEntity {

    private Long budgetId;
    private String bizType;
    private String bizId;
    private String bizName;
    private BigDecimal amount;
    private String remark;
}
