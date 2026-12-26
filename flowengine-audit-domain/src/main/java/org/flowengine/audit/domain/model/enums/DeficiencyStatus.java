package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 缺陷状态机：DRAFT 草稿 → CERTIFIED 已认定 → RECTIFYING 整改中 → CLOSED 已关闭；整改超期可置 ESCALATED 超期升级。
 */
public enum DeficiencyStatus {

    DRAFT("DRAFT", "草稿"),
    CERTIFIED("CERTIFIED", "已认定"),
    RECTIFYING("RECTIFYING", "整改中"),
    CLOSED("CLOSED", "已关闭"),
    ESCALATED("ESCALATED", "超期升级");

    private final String code;

    private final String label;

    DeficiencyStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static DeficiencyStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
