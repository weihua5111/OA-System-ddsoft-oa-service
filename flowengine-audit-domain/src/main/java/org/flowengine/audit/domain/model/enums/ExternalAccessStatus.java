package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 外审授权状态：ACTIVE 有效 / EXPIRED 已过期 / REVOKED 已撤销。
 */
public enum ExternalAccessStatus {

    ACTIVE("ACTIVE", "有效"),
    EXPIRED("EXPIRED", "已过期"),
    REVOKED("REVOKED", "已撤销");

    private final String code;

    private final String label;

    ExternalAccessStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ExternalAccessStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
