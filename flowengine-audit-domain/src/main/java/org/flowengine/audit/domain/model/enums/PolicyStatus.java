package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/** 制度状态：DRAFT 待生效 / EFFECTIVE 现行 / ABOLISHED 已废止 / EXPIRED 已过期。 */
public enum PolicyStatus {

    DRAFT("DRAFT", "待生效"),
    EFFECTIVE("EFFECTIVE", "现行"),
    ABOLISHED("ABOLISHED", "已废止"),
    EXPIRED("EXPIRED", "已过期");

    private final String code;

    private final String label;

    PolicyStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static PolicyStatus fromCode(String code) {
        return Arrays.stream(values()).filter(item -> item.code.equals(code)).findFirst().orElse(null);
    }
}
