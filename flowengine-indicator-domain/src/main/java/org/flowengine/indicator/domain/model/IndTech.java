package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 指标技术属性（契约 IndicatorTech），库中以 tech_json 整体存储。
 */
@Data
@Schema(description = "指标技术属性")
public class IndTech {

    private String platformCode;

    private String attr;

    private String personal;

    private String yoyFormula;

    private String momFormula;

    private String devFormula;

    private String valueType;

    private String monitorCycle;

    private String minCycle;

    private String srcSystem;

    private String srcUnit;

    private String sourceWay;

    private String refreshRange;

    private String dispatchFreq;
}