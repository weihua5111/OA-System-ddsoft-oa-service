package org.flowengine.audit.application.dto;

/**
 * CSA 派单目标描述：方案批量派单时按 单位 × 流程 × 控制 生成任务。
 */
public record CsaTaskCmd(
        String respondentOrgId,
        String respondentOrgName,
        String processName,
        String controlId,
        String respondentId,
        String respondentName,
        String reviewerId,
        String reviewerName
) {
}
