package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 指标派生值（契约 IndicatorDerive）。口径见任务书 §5.1：
 * 率指标同比是百分点差而非百分比；目标为 0 时 yearRate 兜底 0，不得出现 Infinity。
 */
@Data
@Schema(description = "指标派生值")
public class IndDerive {

    private double cur;

    private double prev;

    private double cum;

    private double cumLast;

    private double yoy;

    private double yoyDelta;

    private double mom;

    private double momDelta;

    private double yearRate;
}