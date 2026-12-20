package org.flowengine.asset.application.dto;

import java.math.BigDecimal;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record IdcCableSaveDTO(String fromPortId, String toPortId, String cableType, BigDecimal lengthM, String status) {
}
