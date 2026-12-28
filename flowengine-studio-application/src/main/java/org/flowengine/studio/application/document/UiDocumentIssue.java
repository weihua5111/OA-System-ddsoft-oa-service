package org.flowengine.studio.application.document;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * STUDIO-AI-03-WP2：UI Document v2 结构化校验问题（与前端 WP1 UiDocumentIssue 同口径）。
 * <p>
 * - code=SCHEMA_VIOLATION 时 keyword 给出触发的 JSON Schema 关键字；
 * - 其余 code 为 Schema 无法表达的语义/引用/Catalog 规则（见 UiDocumentRules）。
 * 20261227-chenweihua
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UiDocumentIssue(String code, String path, String message, String severity, String keyword) {

    public static final String SEVERITY_ERROR = "error";
    public static final String SEVERITY_WARNING = "warning";

    public static UiDocumentIssue error(String code, String path, String message) {
        return new UiDocumentIssue(code, path, message, SEVERITY_ERROR, null);
    }

    public static UiDocumentIssue warning(String code, String path, String message) {
        return new UiDocumentIssue(code, path, message, SEVERITY_WARNING, null);
    }

    public static UiDocumentIssue schemaViolation(String path, String keyword, String message) {
        return new UiDocumentIssue("SCHEMA_VIOLATION", path, message, SEVERITY_ERROR, keyword);
    }

    public UiDocumentIssue withSeverity(String newSeverity) {
        return new UiDocumentIssue(code, path, message, newSeverity, keyword);
    }
}
