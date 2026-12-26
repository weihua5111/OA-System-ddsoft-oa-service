package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/** 流程状态：DRAFT 草稿 / ACTIVE 在用 / ARCHIVED 归档。 */
public enum ProcessStatus {

    DRAFT("DRAFT", "草稿"),
    ACTIVE("ACTIVE", "在用"),
    ARCHIVED("ARCHIVED", "归档");

    private final String code;

    private final String label;

    ProcessStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ProcessStatus fromCode(String code) {
        return Arrays.stream(values()).filter(item -> item.code.equals(code)).findFirst().orElse(null);
    }
}
