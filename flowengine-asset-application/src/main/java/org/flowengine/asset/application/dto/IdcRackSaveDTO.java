package org.flowengine.asset.application.dto;

import java.math.BigDecimal;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record IdcRackSaveDTO(String rackCode, String rackName, String locationId, Integer uTotal, BigDecimal powerLimitKw, BigDecimal weightLimitKg, String rowNo, Integer colNo, String orientation, String status, String remark) {
}
