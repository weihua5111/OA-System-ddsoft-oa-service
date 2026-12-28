package org.flowengine.studio.application.ai.validation;

import java.util.List;

/**
 * STUDIO-AI-11-WP2：修复轮单轮记录（用于结果追溯与 SSE repair 事件）。
 * 20261227-chenweihua
 */
public record RepairRoundRecord(
        int round,
        boolean proposalProvided,
        boolean succeeded,
        FailureCategory failureCategory,
        List<StudioAiValidationIssue> issues
) {

    public RepairRoundRecord {
        issues = issues == null ? List.of() : List.copyOf(issues);
    }
}
