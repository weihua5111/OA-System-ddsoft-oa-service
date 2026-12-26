package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/** SoD 冲突状态：OPEN 待处理 / RESOLVED 已整改 / WAIVED 已豁免 / IGNORED 已忽略。 */
public enum SodConflictStatus {

    OPEN("OPEN", "待处理"),
    RESOLVED("RESOLVED", "已整改"),
    WAIVED("WAIVED", "已豁免"),
    IGNORED("IGNORED", "已忽略");

    private final String code;

    private final String label;

    SodConflictStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static SodConflictStatus fromCode(String code) {
        return Arrays.stream(values()).filter(item -> item.code.equals(code)).findFirst().orElse(null);
    }
}
