package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 评价结论：VALID 有效 / INVALID 无效 / NA 暂无结论。判定口径见 EvaluationConclusionRule（R-EVL-001）。
 */
public enum EvalConclusion {

    VALID("VALID", "有效"),
    INVALID("INVALID", "无效"),
    NA("NA", "暂无结论");

    private final String code;

    private final String label;

    EvalConclusion(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static EvalConclusion fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
