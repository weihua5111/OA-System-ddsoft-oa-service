package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_budget_item")
public class AssetMfgBudgetItemPO extends AssetBasePO {

    private Long budgetId;
    private String bizType;
    private String bizId;
    private String bizName;
    private BigDecimal amount;
    private String remark;
}
