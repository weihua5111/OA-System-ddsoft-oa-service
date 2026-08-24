package org.flowengine.domain.model.user.value;

/**
 * 用户状态值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public enum UserStatus {

    NORMAL("0", "正常"),
    DISABLED("1", "停用");

    private final String code;
    private final String name;

    UserStatus(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    public static UserStatus fromCode(String code) {
        if (code == null) return NORMAL;
        for (UserStatus s : values()) {
            if (s.code.equals(code)) return s;
        }
        return NORMAL;
    }
}
