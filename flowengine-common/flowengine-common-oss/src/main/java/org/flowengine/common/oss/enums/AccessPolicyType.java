package org.flowengine.common.oss.enums;

/**
 * 桶访问策略配置
 *
 * @author 陈伟华
 * @since JDK 25
 */
public enum AccessPolicyType {

    /**
     * private
     */
    PRIVATE("0"),

    /**
     * public
     */
    PUBLIC("1"),

    /**
     * custom
     */
    CUSTOM("2");

    /**
     * 桶 权限类型（数据库值）
     */
    private final String type;

    AccessPolicyType(String type) {
        this.type = type;
    }

    public String getType() {
        return type;
    }

    public static AccessPolicyType getByType(String type) {
        for (AccessPolicyType value : values()) {
            if (value.getType().equals(type)) {
                return value;
            }
        }
        throw new RuntimeException("'type' not found By " + type);
    }

}
