package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 手册 / 条目状态机：DRAFT → REVIEWING → PUBLISHED → OBSOLETE（废止）。
 */
public enum StdHandbookStatus {

    DRAFT("DRAFT", "草稿"),
    REVIEWING("REVIEWING", "审核中"),
    PUBLISHED("PUBLISHED", "已发布"),
    OBSOLETE("OBSOLETE", "已废止");

    private final String code;

    private final String label;

    StdHandbookStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static StdHandbookStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
