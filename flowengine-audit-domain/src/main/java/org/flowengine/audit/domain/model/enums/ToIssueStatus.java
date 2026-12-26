package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 发现转 W5 问题台账状态：NONE 未转 / PENDING 待转 / ISSUED 已转。W5 表未建前只标记状态并留扩展点。
 */
public enum ToIssueStatus {

    NONE("NONE", "未转"),
    PENDING("PENDING", "待转"),
    ISSUED("ISSUED", "已转");

    private final String code;

    private final String label;

    ToIssueStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ToIssueStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
