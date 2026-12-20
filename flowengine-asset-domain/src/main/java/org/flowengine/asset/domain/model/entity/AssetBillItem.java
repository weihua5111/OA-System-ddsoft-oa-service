package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 单据明细；生效/冲销逐行回写资产并写事件流水；显式字段便于领域策略直接校验，不依赖持久化框架。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetBillItem extends AssetBaseEntity {

    private Long billId;
    private String billNo;
    private Long assetId;
    private String assetNo;
    private String assetName;
    private Integer quantity = 1;
    private String unit;
    private BigDecimal unitPrice;
    private String beforeValue;
    private String afterValue;
    private String itemStatus = "PENDING";
    private String failReason;
    private Integer sortOrder = 0;
}
