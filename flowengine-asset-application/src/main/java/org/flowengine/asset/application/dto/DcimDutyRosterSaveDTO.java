package org.flowengine.asset.application.dto;

import java.time.LocalDate;
/** DCIM 值班排班 写操作入参；record 只做入参，不带业务行为。 */
public record DcimDutyRosterSaveDTO(LocalDate dutyDate, String shift, String operator, String backupOperator) {
}
