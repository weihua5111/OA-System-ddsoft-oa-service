package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 20260405-指标配置请求 DTO
 */
@Builder
@Data
@Schema(description = "指标配置请求参数")
public class IndicatorConfigRequestDTO {

    @Schema(description = "指标ID")
    private Integer formId;

    @Schema(description = "预警阈值")
    private String warningThreshold;

    @Schema(description = "预警规则")
    private String warningRule;

    @Schema(description = "通知方式")
    private String notifyType;

    @Schema(description = "预警周期")
    private String warningCycle;

    @Schema(description = "风险预警")
    private String riskWarning;

    @Schema(description = "预警设置")
    private String warning;

    @Schema(description = "轻度预警设置")
    private String lightWarningSetting;
}