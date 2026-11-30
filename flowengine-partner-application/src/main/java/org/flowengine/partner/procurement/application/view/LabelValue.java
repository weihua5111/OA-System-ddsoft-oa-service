package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 标签-计数对（契约 06 卷 §6.7 stage-funnel / §6.8 home/category-distribution 的 {label,value}[]）。
 * value 为项目数（整数）。
 *
 */
@Data
@Accessors(chain = true)
public class LabelValue {

    private String label;
    private Integer value = 0;
}