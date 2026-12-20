package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 采购入库明细；过账按行增加备件库存并写流水；显式字段便于领域策略直接校验，不依赖持久化框架。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetStockInItem extends AssetBaseEntity {

    private Long stockInId;
    private String stockInNo;
    private String partCode;
    private String partName;
    private String spec;
    private String unit;
    private Integer quantity = 1;
    private BigDecimal unitPrice;
    private BigDecimal amount;
    private String batchNo;
    private String location;
}
