package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.EvaluationReport;
import org.flowengine.audit.domain.model.entity.EvaluationSection;

import java.util.List;

/** 评价报告详情：主档 + 章节。 */
public record EvaluationDetail(EvaluationReport report, List<EvaluationSection> sections) {
}
