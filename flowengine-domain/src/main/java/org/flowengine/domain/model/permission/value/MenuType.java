package org.flowengine.domain.model.permission.value;

/**
 * 菜单类型值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public enum MenuType {

    DIRECTORY("M", "目录"),
    MENU("C", "菜单"),
    BUTTON("F", "按钮"),
    LINK("L", "链接");

    private final String code;
    private final String name;

    MenuType(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    public static MenuType fromCode(String code) {
        if (code == null) return MENU;
        for (MenuType t : values()) {
            if (t.code.equals(code)) return t;
        }
        return MENU;
    }
}
