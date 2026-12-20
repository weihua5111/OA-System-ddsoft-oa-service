package org.flowengine.asset.application.dto;

public record SupplierSaveDTO(String id, String supplierCode, String supplierName, String creditCode,
                              String supplierType, String contactName, String contactPhone,
                              String contactEmail, String isMaintProvider, String serviceLevel,
                              String bankAccount, String remark, Integer revision) {
}
