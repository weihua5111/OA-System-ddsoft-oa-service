package org.flowengine.asset.application.dto;

/** 折旧会计期间；状态独立记录，结账后禁止再计提；record 只做入参，不带业务行为。 */
public record DepreciationPeriodSaveDTO(String period, String periodStart, String periodEnd, String remark) {
}
