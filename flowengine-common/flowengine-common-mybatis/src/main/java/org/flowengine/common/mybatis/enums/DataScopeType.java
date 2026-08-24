package org.flowengine.common.mybatis.enums;

/**
 * 数据权限类型枚举
 *
 * @author 陈伟华
 * @since JDK 25
 */
public enum DataScopeType {

    /**
     * 全部数据权限
     */
    ALL("0"),
    /**
     * 自定义数据权限
     */
    CUSTOM("1"),
    /**
     * 本部门数据权限
     */
    DEPT("2"),
    /**
     * 本部门及以下数据权限
     */
    DEPT_AND_CHILD("3"),
    /**
     * 仅本人数据权限
     */
    SELF("4"),
    /**
     * 本部门及以下数据权限（包含本级）
     */
    DEPT_WITH_SELF("5");

    private final String code;

    DataScopeType(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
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
