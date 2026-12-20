package org.flowengine.asset.application.dto;

/** BOM 明细入参；record 只做入参，不带业务行为。 */
public record BomItemDTO(Integer level, String partNo, String partName, Integer qtyPerParent, String unit, String makeBuy, String isCritical, String criticality, String supplier, Integer leadTimeDays, String substitute, String remark, Integer sortOrder) {
}
