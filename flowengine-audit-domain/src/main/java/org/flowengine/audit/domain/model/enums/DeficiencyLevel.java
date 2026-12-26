package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 缺陷等级：MAJOR 重大 / IMPORTANT 重要 / GENERAL 一般。定级口径见 DeficiencyGradingRule（R-DEF-001）。
 */
public enum DeficiencyLevel {

    MAJOR("MAJOR", "重大"),
    IMPORTANT("IMPORTANT", "重要"),
    GENERAL("GENERAL", "一般");

    private final String code;

    private final String label;

    DeficiencyLevel(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static DeficiencyLevel fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
