package org.flowengine.asset.application.dto;

import java.math.BigDecimal;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record IdcTopoNodeSaveDTO(String assetId, BigDecimal posX, BigDecimal posY) {
}
