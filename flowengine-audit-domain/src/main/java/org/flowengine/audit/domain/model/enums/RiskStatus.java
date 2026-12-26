package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 风险状态机：DRAFT → ASSESSED → ACTIVE → CLOSED，DRAFT/ASSESSED 可 CANCELLED。
 * 合法流转由 RiskStateRule 守卫，非法流转统一报 AUD-RISK-409。
 */
public enum RiskStatus {

    DRAFT("DRAFT", "草稿"),
    ASSESSED("ASSESSED", "已评估"),
    ACTIVE("ACTIVE", "监控中"),
    CLOSED("CLOSED", "已关闭"),
    CANCELLED("CANCELLED", "已取消");

    private final String code;

    private final String label;

    RiskStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static RiskStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}