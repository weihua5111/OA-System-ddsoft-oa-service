package org.flowengine.audit.application.dto;

import java.math.BigDecimal;

/**
 * 三维定级计算器入参（不落库，仅返回规则计算明细）。
 */
public record DeficiencyGradeCmd(BigDecimal impactAmount, Integer natureScore, Integer likelihoodScore) {
}
