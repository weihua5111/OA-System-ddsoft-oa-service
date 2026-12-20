package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_depreciation_period")
public class AssetDepreciationPeriodPO extends AssetBasePO {

    private String period;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private String status;
    private Integer assetCount;
    private BigDecimal totalAmount;
    private String voucherNo;
    private LocalDateTime closeTime;
    private String remark;
}