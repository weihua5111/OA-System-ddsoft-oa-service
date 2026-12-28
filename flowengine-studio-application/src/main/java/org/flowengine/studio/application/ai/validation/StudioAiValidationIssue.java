package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * STUDIO-AI-11：结构化校验问题（与 SSE v2 validation 事件的 errors 条目对齐）。
 * <p>
 * path/code/message/hint/severity 为契约字段；category 为失败分类（指标/归类用）。
 * 模型输出视为不可信数据：问题列表只描述数据，不执行任何内容。20261227-chenweihua
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StudioAiValidationIssue(
        String path,
        String code,
        String message,
        String hint,
        String severity,
        FailureCategory category
) {

    public static final String SEVERITY_ERROR = "error";
    public static final String SEVERITY_WARNING = "warning";

    public StudioAiValidationIssue {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
        severity = severity == null || severity.isBlank() ? SEVERITY_ERROR : severity;
        category = category == null ? FailureCategory.fromCode(code) : category;
    }

    public static StudioAiValidationIssue error(String path, String code, String message,
                                               String hint, FailureCategory category) {
        return new StudioAiValidationIssue(path, code, message, hint, SEVERITY_ERROR, category);
    }

    public static StudioAiValidationIssue warning(String path, String code, String message,
                                                  String hint, FailureCategory category) {
        return new StudioAiValidationIssue(path, code, message, hint, SEVERITY_WARNING, category);
    }

    public boolean isError() {
        return SEVERITY_ERROR.equals(severity);
    }

    /** SSE v2 validation/repair 事件中的错误条目（path/code/message/hint/severity）。 */
    public Map<String, Object> toEventMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("path", path);
        map.put("code", code);
        map.put("message", message);
        if (hint != null) {
            map.put("hint", hint);
        }
        map.put("severity", severity);
        return map;
    }
}
