package org.flowengine.asset.application.dto;

/** 备件主数据入参；on_hand 不开放修改；record 只做入参，不带业务行为。 */
public record SparePartSaveDTO(String partCode, String partName, String spec, String unit, String category, String abc, String isCritical, java.math.BigDecimal price, Integer leadTimeDays, Integer safetyStock, Integer reorderPoint, String location, Integer revision) {
}
