package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * POST /api/analysis/anomaly 的返回体（契约 anomalyDetect）。
 */
@Data
@Schema(description = "指标异常检测与归因结果")
public class IndAnomalyDetectResult {

    /** 请求的指标 id；空表示全部在用指标 */
    private String indicatorId;

    private int statYear;

    /** 请求的月份；空表示全年度 */
    private Integer monthNo;

    /** 偏差率阈值（%），绝对值大于等于该值判异常 */
    private double threshold;

    /** 参与检测的有效来源行数（ty_value 非空） */
    private int totalRows;

    private int anomalyCount;

    private List<IndAnomalyFinding> items = new ArrayList<>();

    /** 参与计算的真实表，便于前端标注来源 */
    private List<String> sources = List.of("ind_indicator", "ind_series_value", "ind_alert_result");
}
