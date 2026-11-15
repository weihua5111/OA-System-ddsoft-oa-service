package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 单位换算（契约 UnitConversion）：目标单位 = 源值 × factor。
 */
@Data
@Schema(description = "单位换算")
public class IndUnitConversion {

    private String from;

    private String to;

    private double factor;

    /** 适用层级，如「网/省/地市」 */
    private String levels;
}