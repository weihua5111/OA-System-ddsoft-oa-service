package org.flowengine.domain.model.user.value;

/**
 * 用户性别值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public enum UserGender {

    MALE("0", "男"),
    FEMALE("1", "女"),
    UNKNOWN("2", "未知");

    private final String code;
    private final String name;

    UserGender(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    public static UserGender fromCode(String code) {
        if (code == null) return UNKNOWN;
        for (UserGender g : values()) {
            if (g.code.equals(code)) return g;
        }
        return UNKNOWN;
    }
}
