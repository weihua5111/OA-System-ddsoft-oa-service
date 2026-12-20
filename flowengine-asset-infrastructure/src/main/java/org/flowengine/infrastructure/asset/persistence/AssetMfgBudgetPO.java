package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_budget")
public class AssetMfgBudgetPO extends AssetBasePO {

    private String budgetCode;
    private String budgetName;
    private Integer fiscalYear;
    private BigDecimal totalAmount;
    private BigDecimal usedAmount;
    private String status;
}
