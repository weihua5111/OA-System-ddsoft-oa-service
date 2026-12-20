package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 折旧计提明细；一次期间一行一资产，POSTED 后不可重复计提；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetDepreciation extends AssetBaseEntity {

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