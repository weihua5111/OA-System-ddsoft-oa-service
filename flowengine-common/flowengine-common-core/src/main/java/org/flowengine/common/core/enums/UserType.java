package org.flowengine.common.core.enums;

/**
 * 用户类型
 *
 * @author 陈伟华
 */
public enum UserType {

    /**
     * 后台系统用户
     */
    SYS_USER("sys_user"),

    /**
     * 移动客户端用户
     */
    APP_USER("app_user");

    private final String userType;

    UserType(String userType) {
        this.userType = userType;
    }

    public String getUserType() {
        return userType;
    }

    public static UserType getUserType(String str) {
        for (UserType value : values()) {
            if (str != null && str.contains(value.userType)) {
                return value;
            }
        }
        throw new RuntimeException("'UserType' not found By " + str);
    }
}
