package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_depreciation")
public class AssetDepreciationPO extends AssetBasePO {

    private String period;
    private Long assetId;
    private String assetNo;
    private String assetName;
    private String method;
    private BigDecimal originalValue;
    private Integer usefulLife;
    private Integer usedMonths;
    private BigDecimal periodAmount;
    private BigDecimal accumulatedBefore;
    private BigDecimal accumulatedAfter;
    private BigDecimal netValue;
    private BigDecimal tailAdjust;
    private String voucherNo;
    private String postStatus;
    private String calcNote;
}