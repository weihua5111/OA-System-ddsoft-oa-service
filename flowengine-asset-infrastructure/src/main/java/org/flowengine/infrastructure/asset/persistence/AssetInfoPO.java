package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_info")
public class AssetInfoPO extends AssetBasePO {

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
    private Integer quantity;
    private String extJson;
    private String isFixedAsset;
    private String isItAsset;
    private Long deptId;
    private Long ownerUserId;
    private Long userId;
    private Long keeperUserId;
    private String costCenter;
    private Long locationId;
    private String locationPath;
    private String status;
    private String useStatus;
    private String isIdle;
    private Integer idleDays;
    private String isUnderWarranty;
    private String currency;
    private BigDecimal originalValue;
    private LocalDate purchaseDate;
    private LocalDate enableDate;
    private Integer usefulLife;
    private BigDecimal salvageRate;
    private BigDecimal salvageValue;
    private String depreciationMethod;
    private String depreciationStartPeriod;
    private BigDecimal accumulatedDepreciation;
    private BigDecimal impairment;
    private BigDecimal netValue;
    private String isDepreciatedFull;
    private String valueConfirmed;
    private Long bookId;
    private Long supplierId;
    private String purchaseContractNo;
    private String purchaseOrderNo;
    private String invoiceNo;
    private String acceptBillNo;
    private LocalDate warrantyStart;
    private LocalDate warrantyEnd;
    private String warrantyTerms;
    private String criticality;
    private Integer maintCycle;
    private Long maintContractId;
    private LocalDate lastMaintDate;
    private LocalDate nextMaintDate;
    private Integer repairCount;
    private BigDecimal repairCost;
    private BigDecimal downtimeHours;
    private LocalDate lastInspectDate;
    private BigDecimal meterValue;
    private String meterUnit;
    private Long mainImageFileId;
    private String remark;
}
