package org.flowengine.domain.model.oa.menu.value;

import java.util.Arrays;
import java.util.List;

/**
 * 菜单验证类型值对象
 *
 * @author ChenWeihua
 */
public enum MenuVerifyTypeEnum {
    NONE(0, "无验证"),
    PASSWORD(1, "密码验证"),
    USER(2, "用户验证"),
    DEPT(3, "部门验证"),
    ROLE(4, "角色验证");

    private final int code;
    private final String description;

    MenuVerifyTypeEnum(int code, String description) {
        this.code = code;
        this.description = description;
    }

    public int getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static MenuVerifyTypeEnum fromCode(int code) {
        return Arrays.stream(values())
                .filter(e -> e.code == code)
                .findFirst()
                .orElse(NONE);
    }

    public boolean requiresPassword() {
        return this == PASSWORD;
    }

    public boolean requiresUser() {
        return this == USER;
    }

    public boolean requiresDept() {
        return this == DEPT;
    }

    public boolean requiresRole() {
        return this == ROLE;
    }

    public static List<MenuVerifyTypeEnum> asList() {
        return Arrays.asList(values());
    }
}
