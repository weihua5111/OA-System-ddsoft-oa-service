package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * STUDIO-AI-11：校验/归一化结果（结构化错误列表 + 归一化记录 + 归一化后的候选文档）。
 * <p>
 * ok 仅由 severity=error 的问题决定；warning（如归一化提示）不阻塞通过，但始终保留在 issues 中。
 * 20261227-chenweihua
 */
public final class StudioAiValidationResult {

    private final boolean ok;
    private final List<StudioAiValidationIssue> issues;
    private final List<StudioAiNormalization> normalizations;
    private final JsonNode normalizedDocument;

    public StudioAiValidationResult(boolean ok,
                                    List<StudioAiValidationIssue> issues,
                                    List<StudioAiNormalization> normalizations,
                                    JsonNode normalizedDocument) {
        this.issues = issues == null ? List.of() : List.copyOf(issues);
        this.normalizations = normalizations == null ? List.of() : List.copyOf(normalizations);
        this.normalizedDocument = normalizedDocument;
        boolean hasError = this.issues.stream().anyMatch(StudioAiValidationIssue::isError);
        this.ok = ok && !hasError;
    }

    public boolean ok() {
        return ok;
    }

    /** 全部结构化问题（error + warning，顺序稳定）。 */
    public List<StudioAiValidationIssue> issues() {
        return issues;
    }

    public List<StudioAiValidationIssue> errors() {
        return issues.stream().filter(StudioAiValidationIssue::isError).toList();
    }

    public List<StudioAiValidationIssue> warnings() {
        return issues.stream().filter(issue -> !issue.isError()).toList();
    }

    public List<StudioAiNormalization> normalizations() {
        return normalizations;
    }

    public boolean hasNormalization(String code) {
        return normalizations.stream().anyMatch(item -> item.code().equals(code));
    }

    /** 归一化后的候选文档（深拷贝后的新对象；输入不是对象/数组时可能为 null）。 */
    public JsonNode normalizedDocument() {
        return normalizedDocument;
    }

    /** 失败分类聚合（按 issues 顺序去重）。 */
    public List<FailureCategory> failureCategories() {
        List<FailureCategory> categories = new ArrayList<>();
        for (StudioAiValidationIssue issue : issues) {
            if (issue.isError() && issue.category() != null && !categories.contains(issue.category())) {
                categories.add(issue.category());
            }
        }
        return List.copyOf(categories);
    }

    /** 首个阻塞错误的分类；通过时返回 null。 */
    public FailureCategory primaryFailureCategory() {
        return issues.stream()
                .filter(StudioAiValidationIssue::isError)
                .map(StudioAiValidationIssue::category)
                .findFirst()
                .orElse(null);
    }

    /** SSE v2 validation 事件 data：{ ok, errors: [ {path, code, message, hint, severity} ] }。 */
    public Map<String, Object> toValidationEventData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ok", ok);
        data.put("errors", issues.stream().map(StudioAiValidationIssue::toEventMap).toList());
        return data;
    }

    /** SSE v2 repair 事件 data：{ round, errors: [...] }。 */
    public Map<String, Object> toRepairEventData(int round) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("round", round);
        data.put("errors", issues.stream().map(StudioAiValidationIssue::toEventMap).toList());
        return data;
    }
}
