package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 单位口径聚合（ind_unit_value 表的领域形状）。cur/cum/cumLast/planCum 由采集链路刷新，
 * units 端点据此现算 yoy/yearRate/level，不再像演示态那样哈希抖动。
 */
@Data
@Schema(description = "单位口径聚合")
public class IndUnitAgg {

    private String orgId;

    private double cur;

    private double cum;

    private double cumLast;

    private double planCum;
}