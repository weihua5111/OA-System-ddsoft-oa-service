package org.flowengine.studio.application.document;

import java.util.ArrayList;
import java.util.List;

/**
 * STUDIO-AI-03-WP2：校验摘要（与前端 WP1 UiDocumentValidationSummary 同结构）。
 * 20261227-chenweihua
 */
public record UiDocumentValidationSummary(
        boolean ok,
        List<UiDocumentIssue> errors,
        List<UiDocumentIssue> warnings,
        List<UiDocumentIssue> issues) {

    public static UiDocumentValidationSummary summarize(List<UiDocumentIssue> issues) {
        List<UiDocumentIssue> errors = new ArrayList<>();
        List<UiDocumentIssue> warnings = new ArrayList<>();
        for (UiDocumentIssue issue : issues) {
            if (UiDocumentIssue.SEVERITY_ERROR.equals(issue.severity())) {
                errors.add(issue);
            } else if (UiDocumentIssue.SEVERITY_WARNING.equals(issue.severity())) {
                warnings.add(issue);
            }
        }
        return new UiDocumentValidationSummary(errors.isEmpty(), List.copyOf(errors), List.copyOf(warnings),
                List.copyOf(issues));
    }
}
