package org.flowengine.domain.model.role.value;

/**
 * 数据权限范围值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public enum DataScope {

    ALL("1", "全部数据权限"),
    CUSTOM("2", "自定义数据权限"),
    DEPT("3", "本部门数据权限"),
    DEPT_AND_CHILDREN("4", "本部门及以下数据权限"),
    SELF("5", "仅本人数据权限"),
    DEPT_OR_SELF("6", "部门及以下或本人数据权限");

    private final String code;
    private final String name;

    DataScope(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    public static DataScope fromCode(String code) {
        if (code == null) return ALL;
        for (DataScope d : values()) {
            if (d.code.equals(code)) return d;
        }
        return ALL;
    }
}
