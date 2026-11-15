package org.flowengine.indicator.api.dto;

import java.util.List;

/**
 * 20261115-chenweihua
 * 保存目标请求体（契约 targetSave：{id, target, plan?}）。plan 若给必须恰好 12 项。
 */
public record TargetRequest(String id, Double target, List<Double> plan) {
}