package org.flowengine.asset.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
/** DCIM 维保合同 写操作入参；record 只做入参，不带业务行为。 */
public record DcimMaintContractSaveDTO(String contractNo, String supplier, LocalDate startDate, LocalDate endDate, String deviceIds, BigDecimal amount, Integer reminderDays, String status) {
}
