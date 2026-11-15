package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 构成项（契约 ComposeData.items 元素）。ratio 输出为百分比（存储为小数，读时 ×100）。
 */
@Data
@Schema(description = "构成项")
public class IndComposeItem {

    private String name;

    private double value;

    /** 占比 % */
    private double ratio;
}