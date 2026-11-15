package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 单位口径行（契约 UnitValueRow）。接口态 cur/cum 来自 ind_unit_value 聚合表，
 * yoy/yearRate/level 读时现算；hasChildren 由组织树决定（前端据此渲染下钻箭头）。
 */
@Data
@Schema(description = "单位口径行")
public class IndUnitValue {

    private String unitId;

    private String unitName;

    private double cur;

    private double cum;

    private double yoy;

    private double yearRate;

    private String level;

    private boolean hasChildren;
}