package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 备件主数据；库存只能由入库过账驱动；显式字段便于领域策略直接校验，不依赖持久化框架。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetSparePart extends AssetBaseEntity {

    private String partCode;
    private String partName;
    private String spec;
    private String unit;
    private String category;
    private String abc;
    private String isCritical = "0";
    private BigDecimal price;
    private Integer leadTimeDays;
    private Integer onHand = 0;
    private Integer reserved = 0;
    private Integer safetyStock;
    private Integer reorderPoint;
    private String location;
    private LocalDate lastTxnDate;
}
