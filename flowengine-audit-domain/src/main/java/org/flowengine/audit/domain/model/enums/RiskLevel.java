package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 风险等级（按 5×5 评分的分值区间映射，映射规则见 RiskScoringRule）。
 */
public enum RiskLevel {

    CRITICAL("CRITICAL", "重大"),
    HIGH("HIGH", "较大"),
    MEDIUM("MEDIUM", "一般"),
    LOW("LOW", "低");

    private final String code;

    private final String label;

    RiskLevel(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static RiskLevel fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}