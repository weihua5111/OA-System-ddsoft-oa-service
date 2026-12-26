package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 整改措施状态：PENDING 待启动 / IN_PROGRESS 进行中 / DONE 已完成 / VERIFIED 已验证。
 */
public enum DeficiencyActionStatus {

    PENDING("PENDING", "待启动"),
    IN_PROGRESS("IN_PROGRESS", "进行中"),
    DONE("DONE", "已完成"),
    VERIFIED("VERIFIED", "已验证");

    private final String code;

    private final String label;

    DeficiencyActionStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static DeficiencyActionStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
