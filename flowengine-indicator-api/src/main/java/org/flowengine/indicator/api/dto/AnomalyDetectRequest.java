package org.flowengine.indicator.api.dto;

/**
 * 指标异常检测与归因请求体（POST /api/analysis/anomaly）。
 * 全部字段可空：indicatorId 空=全部在用指标，statYear 空=数据中最大年度，
 * monthNo 空=全年度，threshold 空=10（偏差率百分比阈值）。
 */
public record AnomalyDetectRequest(String indicatorId, Integer statYear, Integer monthNo, Double threshold) {
}
