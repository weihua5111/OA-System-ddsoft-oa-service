package org.flowengine.audit.application.dto;

/**
 * 评价报告新增入参。
 */
public record EvaluationCmd(
        String reportName,
        Integer evalYear,
        String period,
        String scopeText,
        String orgId,
        String orgName,
        String remark) {
}
