package org.flowengine.domain.model.dept.value;

/**
 * 部门类别值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public enum DeptCategory {

    PRIMARY("1", "主部门"),
    SECONDARY("2", "子部门");

    private final String code;
    private final String name;

    DeptCategory(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    public static DeptCategory fromCode(String code) {
        if (code == null) return SECONDARY;
        for (DeptCategory c : values()) {
            if (c.code.equals(code)) return c;
        }
        return SECONDARY;
    }
}
