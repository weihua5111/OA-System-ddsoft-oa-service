package org.flowengine.audit.domain.model.enums;

/**
 * 控制状态：ACTIVE 运行中 / INACTIVE 停用 / INVALID 失效（关键控制不可删除，只能置失效）。
 */
public enum ControlStatus {

    ACTIVE("ACTIVE", "运行中"),
    INACTIVE("INACTIVE", "停用"),
    INVALID("INVALID", "失效");

    private final String code;

    private final String label;

    ControlStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ControlStatus fromCode(String code) {
        for (ControlStatus item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}