package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 认证-控制符合性评价：COMPLIANT 符合 / PARTIAL 部分符合 / NON_COMPLIANT 不符合 / NA 不适用。
 */
public enum CertControlAssessment {

    COMPLIANT("COMPLIANT", "符合"),
    PARTIAL("PARTIAL", "部分符合"),
    NON_COMPLIANT("NON_COMPLIANT", "不符合"),
    NA("NA", "不适用");

    private final String code;

    private final String label;

    CertControlAssessment(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static CertControlAssessment fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
