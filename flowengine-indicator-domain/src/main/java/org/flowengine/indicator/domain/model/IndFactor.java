package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 因子拆解行（契约 indicatorFactors 返回形状）。
 * 率指标拆分子/分母，量指标按构成项；note 形如「52.0% 占比」。
 */
@Data
@Schema(description = "因子拆解行")
public class IndFactor {

    private String name;

    /** 构成项/分子/分母 */
    private String role;

    private double value;

    private String unit;

    private String note;
}