package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 风险维度（与分类框架的一级分类一一对应）。
 */
public enum RiskDimension {

    STRATEGY("STRATEGY", "战略风险"),
    FINANCE("FINANCE", "财务风险"),
    OPERATION("OPERATION", "运营风险"),
    COMPLIANCE("COMPLIANCE", "法律合规风险"),
    IT("IT", "信息科技风险"),
    FRAUD("FRAUD", "舞弊风险"),
    INTEGRITY("INTEGRITY", "廉洁风险");

    private final String code;

    private final String label;

    RiskDimension(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static RiskDimension fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }

    public static String labelOf(String code) {
        RiskDimension d = fromCode(code);
        return d == null ? code : d.label;
    }
}