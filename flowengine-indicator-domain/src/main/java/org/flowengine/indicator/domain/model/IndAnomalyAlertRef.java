package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 异常归因引用的告警结果（ind_alert_result 的一行），作为检测结论的旁证。
 */
@Data
@Schema(description = "异常归因引用的告警结果（ind_alert_result）")
public class IndAnomalyAlertRef {

    private String id;

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    private String cycle;

    private Double value;

    private Double target;

    private Double dev;

    private String level;

    private Integer streak;

    private String ruleId;

    private String runbook;

    private String tenantId;
}
