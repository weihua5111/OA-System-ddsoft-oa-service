package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 资产卡片。20261219-chenweihua：字段与 DDL 一一对应，关键字段由 AssetEditPolicy 拦截，
 * 状态类字段只能由单据或内部服务修改，M1 不提供公开建卡端点。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetInfo extends AssetBaseEntity {

    private String assetNo;
    private String assetName;
    private Long categoryId;
    private String categoryPath;
    private String externalSystem;
    private String externalNo;
    private String serialNo;
    private String rfidNo;
    private String barcode;
    private Long brandId;
    private String brandName;
    private String model;
    private String unit;
    private Integer quantity = 1;
    private String extJson;
    private String isFixedAsset = "1";
    private String isItAsset = "0";
    private Long deptId;
    private Long ownerUserId;
    private Long userId;
    private Long keeperUserId;
    private String costCenter;
    private Long locationId;
    private String locationPath;
    private String status = "IDLE";
    private String useStatus = "IDLE";
    private String isIdle = "0";
    private Integer idleDays;
    private String isUnderWarranty = "0";
    private String currency = "CNY";
    private BigDecimal originalValue;
    private LocalDate purchaseDate;
    private LocalDate enableDate;
    private Integer usefulLife;
    private BigDecimal salvageRate;
    private BigDecimal salvageValue;
    private String depreciationMethod;
    private String depreciationStartPeriod;
    private BigDecimal accumulatedDepreciation = BigDecimal.ZERO;
    private BigDecimal impairment = BigDecimal.ZERO;
    private BigDecimal netValue;
    private String isDepreciatedFull = "0";
    private String valueConfirmed = "0";
    private Long bookId;
    private Long supplierId;
    private String purchaseContractNo;
    private String purchaseOrderNo;
    private String invoiceNo;
    private String acceptBillNo;
    private LocalDate warrantyStart;
    private LocalDate warrantyEnd;
    private String warrantyTerms;
    private String criticality = "C";
    private Integer maintCycle;
    private Long maintContractId;
    private LocalDate lastMaintDate;
    private LocalDate nextMaintDate;
    private Integer repairCount = 0;
    private BigDecimal repairCost = BigDecimal.ZERO;
    private BigDecimal downtimeHours = BigDecimal.ZERO;
    private LocalDate lastInspectDate;
    private BigDecimal meterValue;
    private String meterUnit;
    private Long mainImageFileId;
    private String remark;
}
