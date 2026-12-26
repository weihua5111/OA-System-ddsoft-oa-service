package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 风险地图节点状态：DRAFT → ACTIVE → OBSOLETE。
 */
public enum StdRiskMapStatus {

    DRAFT("DRAFT", "草稿"),
    ACTIVE("ACTIVE", "启用"),
    OBSOLETE("OBSOLETE", "已废止");

    private final String code;

    private final String label;

    StdRiskMapStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static StdRiskMapStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
