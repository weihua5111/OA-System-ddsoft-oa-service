package org.flowengine.asset.application.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 资产详情全字段。20261220-chenweihua：金额仍为 String 且无权限时置 null（R-MD-067），
 * 日期沿用 AssetInfoVO 的字符串风格，避免同响应内两种日期格式并存。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetDetailVO extends AssetInfoVO {

    private String serialNo;
    private String rfidNo;
    private String brandName;
    private String model;
    private String unit;
    private String quantity;
    private String extJson;
    private String deptId;
    private String ownerUserId;
    private String userId;
    private String keeperUserId;
    private String accumulatedDepreciation;
    private String impairment;
    private String remark;
    private String externalSystem;
    private String externalNo;
    private String barcode;
    private String costCenter;
    private String purchaseDate;
    private String enableDate;
    private Integer usefulLife;
    private BigDecimal salvageRate;
    private String salvageValue;
    private String depreciationMethod;
    private String depreciationStartPeriod;
    private String supplierId;
    private String supplierName;
    private String purchaseContractNo;
    private String purchaseOrderNo;
    private String invoiceNo;
    private String acceptBillNo;
    private String warrantyStart;
    private String warrantyTerms;
    private Integer maintCycle;
    private String maintContractId;
    private String lastMaintDate;
    private String lastInspectDate;
    private BigDecimal meterValue;
    private String meterUnit;
    private String mainImageFileId;
    private Integer idleDays;
    private Integer repairCount;
    private String repairCost;
    private BigDecimal downtimeHours;
    // 20261220-chenweihua：补实体已有但此前未出参的字段，避免详情页把「有值」显示成「—」
    private String categoryPath;
    private String brandId;
    private String isFixedAsset;
    private String isItAsset;
    private String isIdle;
    private String isUnderWarranty;
    private String currency;
    private String isDepreciatedFull;
    private String valueConfirmed;
    private String bookId;
    private String createBy;
    private String createTime;
    private String updateBy;
    private String updateTime;
}
