package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 外审发现状态：OPEN 待处理 / RECTIFYING 整改中 / RESOLVED 已解决 / CLOSED 已关闭。
 */
public enum ExternalFindingStatus {

    OPEN("OPEN", "待处理"),
    RECTIFYING("RECTIFYING", "整改中"),
    RESOLVED("RESOLVED", "已解决"),
    CLOSED("CLOSED", "已关闭");

    private final String code;

    private final String label;

    ExternalFindingStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ExternalFindingStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
