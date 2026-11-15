package org.flowengine.indicator.api.dto;

/**
 * 20261115-chenweihua
 * 保存考核评分请求体（契约 assessScoreSave：{unitId, score, remark?}）。score 0~100。
 */
public record AssessScoreRequest(String unitId, Double score, String remark) {
}