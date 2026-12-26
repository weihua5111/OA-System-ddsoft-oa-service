package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 条目外部关联类型：制度 / 控制 / 合规义务 / 风险。
 */
public enum StdRelType {

    POLICY("POLICY", "制度"),
    CONTROL("CONTROL", "控制"),
    COMPLIANCE("COMPLIANCE", "合规义务"),
    RISK("RISK", "风险");

    private final String code;

    private final String label;

    StdRelType(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static StdRelType fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
