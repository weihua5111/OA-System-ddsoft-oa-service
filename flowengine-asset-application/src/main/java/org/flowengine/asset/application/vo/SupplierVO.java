package org.flowengine.asset.application.vo;

import lombok.Data;

@Data
public class SupplierVO {
    private String id;
    private String supplierCode;
    private String supplierName;
    private String supplierType;
    private String isMaintProvider;
    private String serviceLevel;
    private String contactName;
    private String contactPhone;
    private String bankAccount;
    private String status;
    private Integer revision;
}
