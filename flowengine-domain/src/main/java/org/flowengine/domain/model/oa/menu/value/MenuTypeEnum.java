package org.flowengine.domain.model.oa.menu.value;

import java.util.Arrays;
import java.util.List;

/**
 * 菜单类型值对象
 *
 * @author ChenWeihua
 */
public enum MenuTypeEnum {
    DIRECTORY(0, "目录"),
    MENU(1, "菜单"),
    BUTTON(2, "按钮"),
    LINK(3, "链接");

    private final int code;
    private final String description;

    MenuTypeEnum(int code, String description) {
        this.code = code;
        this.description = description;
    }

    public int getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static MenuTypeEnum fromCode(int code) {
        return Arrays.stream(values())
                .filter(e -> e.code == code)
                .findFirst()
                .orElse(MENU);
    }

    public static List<MenuTypeEnum> asList() {
        return Arrays.asList(values());
    }
}
