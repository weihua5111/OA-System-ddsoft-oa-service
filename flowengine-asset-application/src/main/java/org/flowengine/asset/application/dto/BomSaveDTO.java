package org.flowengine.asset.application.dto;

/** BOM 版本入参；assetId 为字符串雪花 ID；record 只做入参，不带业务行为。 */
public record BomSaveDTO(String assetId, String changeReason, String effectiveDate, java.util.List<BomItemDTO> items) {
}
