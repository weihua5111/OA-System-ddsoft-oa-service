package org.flowengine.asset.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
/** DCIM 设备扩展 写操作入参；record 只做入参，不带业务行为。 */
public record DcimDeviceExtSaveDTO(Long assetId, String code, String name, String category, String categoryCode, String brand, String model, String serialNo, String mgmtIp, String bmcIp, String businessSystem, String department, String status, String owner, String location, Long rackId, Integer uStart, Integer uCount, BigDecimal powerKw, BigDecimal weightKg, LocalDate warrantyEnd, String contractNo, String supplier, LocalDate purchaseDate, String labelNo, String criticality, Long maintContractId) {
}
