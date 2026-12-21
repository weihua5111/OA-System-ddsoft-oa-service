package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_rack_cap")
public class DcimRackCapPO extends AssetBasePO {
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
