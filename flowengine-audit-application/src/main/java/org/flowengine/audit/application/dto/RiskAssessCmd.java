package org.flowengine.audit.application.dto;

/**
 * 风险评估入参：固有（likelihood/impact）与剩余（residual*）两套 1~5 打分。
 */
public record RiskAssessCmd(
        String assessPeriod,
        Integer likelihood,
        Integer impact,
        Integer residualLikelihood,
        Integer residualImpact,
        String conclusion,
        String suggestion
) {
}