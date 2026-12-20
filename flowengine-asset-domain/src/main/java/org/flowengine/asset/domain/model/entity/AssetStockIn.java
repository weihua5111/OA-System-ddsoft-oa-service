package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 采购入库单；过账是库存增加唯一入口；显式字段便于领域策略直接校验，不依赖持久化框架。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetStockIn extends AssetBaseEntity {

    private String stockInNo;
    private Long supplierId;
    private String supplierName;
    private String purchaseOrderNo;
    private String warehouse;
    private String location;
    private Integer totalQty;
    private BigDecimal totalAmount;
    private String status = "DRAFT";
    private LocalDateTime postTime;
    private Long operatorId;
    private String operatorName;
    private String remark;
}
