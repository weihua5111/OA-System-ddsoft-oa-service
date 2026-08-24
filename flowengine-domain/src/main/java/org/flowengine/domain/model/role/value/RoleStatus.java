package org.flowengine.domain.model.role.value;

/**
 * 角色状态值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public enum RoleStatus {

    NORMAL("0", "正常"),
    DISABLED("1", "停用");

    private final String code;
    private final String name;

    RoleStatus(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    public static RoleStatus fromCode(String code) {
        if (code == null) return NORMAL;
        for (RoleStatus s : values()) {
            if (s.code.equals(code)) return s;
        }
        return NORMAL;
    }
}
