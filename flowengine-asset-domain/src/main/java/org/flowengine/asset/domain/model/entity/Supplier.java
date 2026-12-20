package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 供应商。20261219-chenweihua：银行账号高敏感，VO 层默认置空，不随列表下发。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Supplier extends AssetBaseEntity {

    private String supplierCode;
    private String supplierName;
    private String creditCode;
    private String supplierType;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String isMaintProvider = "0";
    private String serviceLevel;
    private String bankAccount;
    private String status = "0";
    private String remark;
}
