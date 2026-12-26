package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 认证状态：PLANNED 计划中 / ACTIVE 有效 / EXPIRED 已过期 / REVOKED 已撤销 / FAIL 审核未通过。
 */
public enum CertStatus {

    PLANNED("PLANNED", "计划中"),
    ACTIVE("ACTIVE", "有效"),
    EXPIRED("EXPIRED", "已过期"),
    REVOKED("REVOKED", "已撤销"),
    FAIL("FAIL", "未通过");

    private final String code;

    private final String label;

    CertStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static CertStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
