package org.flowengine.domain.model.dept.value;

/**
 * 部门状态值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public enum DeptStatus {

    NORMAL("0", "正常"),
    DISABLED("1", "停用");

    private final String code;
    private final String name;

    DeptStatus(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    public static DeptStatus fromCode(String code) {
        if (code == null) return NORMAL;
        for (DeptStatus s : values()) {
            if (s.code.equals(code)) return s;
        }
        return NORMAL;
    }
}
