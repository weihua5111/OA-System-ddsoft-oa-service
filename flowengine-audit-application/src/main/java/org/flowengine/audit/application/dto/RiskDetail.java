package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.Risk;
import org.flowengine.audit.domain.model.entity.RiskAssessment;

import java.util.List;

/**
 * 风险详情：主档 + 评估历史。
 */
public record RiskDetail(Risk risk, List<RiskAssessment> assessments) {
}