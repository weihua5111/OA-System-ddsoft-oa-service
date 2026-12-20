package org.flowengine.asset.application.dto;

/** 验收单；一次验收可建多张卡片，生成的资产ID列表随单留痕；record 只做入参，不带业务行为。 */
public record AcceptanceSaveDTO(String orderId, String remark) {
}
