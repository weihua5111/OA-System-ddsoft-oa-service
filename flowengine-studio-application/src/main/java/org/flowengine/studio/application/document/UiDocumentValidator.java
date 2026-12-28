package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * STUDIO-AI-03-WP2：UI Document v2 同源校验入口。
 * <p>
 * 单一真源：结构校验由 {@code spec/studio/ui-document-v2.schema.json} 经 JsonSchemaValidator 驱动，
 * 语义/引用/Catalog 规则由 UiDocumentRules 补充；与前端 WP1 document.ts 的 validateUiDocument 同口径。
 * 20261227-chenweihua
 */
public final class UiDocumentValidator {

    private UiDocumentValidator() {
    }

    /**
     * 校验任意文档（v2 Schema + 语义规则），返回结构化摘要。
     * 结构非法（非对象）返回 INVALID_DOCUMENT，不抛异常；Schema 文件加载失败抛 UiDocumentSchemaLoadException。
     */
    public static UiDocumentValidationSummary validate(JsonNode doc, UiDocumentValidateOptions options) {
        UiDocumentValidateOptions opts = options == null ? UiDocumentValidateOptions.defaults() : options;
        if (doc == null || !doc.isObject()) {
            return UiDocumentValidationSummary.summarize(List.of(UiDocumentIssue.error(
                    "INVALID_DOCUMENT", "$",
                    "文档必须是 JSON 对象（实际 " + UiDocumentJson.typeName(doc) + "）")));
        }
        List<UiDocumentIssue> issues = collectValidationIssues(doc, opts);
        return UiDocumentValidationSummary.summarize(issues);
    }

    /** Schema 问题 + 规则问题合并（总条数截断到 maxIssues，与前端 collectValidationIssues 一致）。 */
    public static List<UiDocumentIssue> collectValidationIssues(JsonNode doc, UiDocumentValidateOptions options) {
        UiDocumentValidateOptions opts = options == null ? UiDocumentValidateOptions.defaults() : options;
        JsonNode schema = loadSchema(opts);
        int maxIssues = Math.max(1, opts.maxIssues());
        List<JsonSchemaValidator.JsonSchemaIssue> schemaIssues =
                JsonSchemaValidator.validate(doc, schema, maxIssues);
        List<UiDocumentIssue> issues = new ArrayList<>(schemaIssues.size() + 8);
        for (JsonSchemaValidator.JsonSchemaIssue item : schemaIssues) {
            issues.add(UiDocumentIssue.schemaViolation(item.path(), item.keyword(), item.message()));
        }
        List<UiDocumentIssue> ruleIssues = UiDocumentRules.validate(doc, opts);
        issues.addAll(ruleIssues);
        if (issues.size() > maxIssues) {
            return new ArrayList<>(issues.subList(0, maxIssues));
        }
        return issues;
    }

    private static JsonNode loadSchema(UiDocumentValidateOptions options) {
        String override = options.schemaPath();
        Path path;
        if (override != null && !override.isBlank()) {
            path = UiDocumentSchemaLoader.resolveExplicitPath(override, null);
        } else {
            path = UiDocumentSchemaLoader.resolveDefaultPath();
        }
        return UiDocumentSchemaLoader.loadCached(path);
    }
}
