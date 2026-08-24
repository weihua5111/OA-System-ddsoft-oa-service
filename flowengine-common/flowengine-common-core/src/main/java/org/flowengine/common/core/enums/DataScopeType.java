package org.flowengine.common.core.enums;

/**
 * 数据权限类型枚举
 *
 * @author flowengine
 */
public enum DataScopeType {

    ALL("0"),
    CUSTOM("1"),
    DEPT("2"),
    DEPT_AND_CHILD("3"),
    SELF("4"),
    DEPT_WITH_SELF("5");

    private final String code;

    DataScopeType(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public static DataScopeType findCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        for (DataScopeType type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return null;
    }

    public static DataScopeType getByCode(String code) {
        for (DataScopeType type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return ALL;
    }
}
