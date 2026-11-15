package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndIndicatorPatch;

/**
 * 20261115-chenweihua
 * 更新指标请求体（契约 indicatorUpdate：{id, data: Partial<Indicator>}）。
 * 补丁用全装箱的 IndIndicatorPatch，null 字段表示本次不改。
 */
public record IndicatorUpdateRequest(String id, IndIndicatorPatch data) {
}