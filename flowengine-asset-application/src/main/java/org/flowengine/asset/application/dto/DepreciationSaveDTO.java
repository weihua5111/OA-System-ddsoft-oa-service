package org.flowengine.asset.application.dto;

/** 折旧计提明细；一次期间一行一资产，POSTED 后不可重复计提；record 只做入参，不带业务行为。 */
public record DepreciationSaveDTO() {
}
