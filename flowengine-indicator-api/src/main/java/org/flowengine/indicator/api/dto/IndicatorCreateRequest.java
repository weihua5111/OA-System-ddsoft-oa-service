package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndIndicatorDraft;

/**
 * 20261115-chenweihua
 * 新建指标请求体（契约 indicatorCreate：{data: IndicatorDraft}）。
 */
public record IndicatorCreateRequest(IndIndicatorDraft data) {
}