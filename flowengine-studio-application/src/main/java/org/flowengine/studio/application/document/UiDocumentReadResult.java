package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * STUDIO-AI-03-WP2：文档读取结果（与前端 WP1 UiDocumentReadResult 同结构）。
 * 20261227-chenweihua
 */
public record UiDocumentReadResult(
        boolean ok,
        JsonNode document,
        String upgradedFrom,
        List<UiDocumentIssue> errors,
        List<UiDocumentIssue> warnings,
        List<UiDocumentIssue> issues) {

    static UiDocumentReadResult success(JsonNode document, String upgradedFrom,
                                        List<UiDocumentIssue> warnings, List<UiDocumentIssue> issues) {
        return new UiDocumentReadResult(true, document, upgradedFrom, List.of(),
                List.copyOf(warnings), List.copyOf(issues));
    }

    static UiDocumentReadResult failure(List<UiDocumentIssue> errors, List<UiDocumentIssue> warnings,
                                        String upgradedFrom) {
        List<UiDocumentIssue> issues = new java.util.ArrayList<>(errors.size() + warnings.size());
        issues.addAll(errors);
        issues.addAll(warnings);
        return new UiDocumentReadResult(false, null, upgradedFrom, List.copyOf(errors),
                List.copyOf(warnings), List.copyOf(issues));
    }
}
