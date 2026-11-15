package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 指标新建表单提交体（契约 IndicatorDraft）：只含用户可填字段，其余由后端补默认值。
 * 可选数值一律装箱：null 表示「未填」走默认值，不能与 0 混淆。
 */
@Data
@Schema(description = "指标新建提交体")
public class IndIndicatorDraft {

    private String code;

    private String name;

    private String domain;

    private String unit;

    /** amount 量指标 / rate 率指标 */
    private String kind;

    /** 1 正向 / -1 负向；缺省按正向 */
    private Integer dir;

    private String dept;

    private Double base;

    private Double target;

    private String source;

    private String cycle;

    /** 来源系统（tech.srcSystem 用），缺省「待溯源」 */
    private String srcSystem;

    private String definition;

    private String formula;

    private Integer precision;

    private String levels;

    private String firstOut;
}