package org.flowengine.configuration.domain.model.configuration.value;

/**
 * 配置类型枚举值对象
 * 定义配置项的数据类型
 *
 * @author 陈伟华 Team
 */
public enum ConfigType {

    STRING("string", "字符串"),
    NUMBER("number", "数字"),
    BOOLEAN("boolean", "布尔值"),
    JSON("json", "JSON对象"),
    ARRAY("array", "数组"),
    DATE("date", "日期"),
    DATETIME("datetime", "日期时间"),
    TEXT("text", "长文本"),
    ENUM("enum", "枚举选项"),
    FILE("file", "文件路径"),
    URL("url", "URL地址"),
    EMAIL("email", "邮箱地址"),
    PASSWORD("password", "密码"),
    IP("ip", "IP地址"),
    COLOR("color", "颜色值");

    private final String code;
    private final String description;

    ConfigType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String code() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static ConfigType fromCode(String code) {
        if (code == null) {
            return STRING;
        }
        for (ConfigType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return STRING;
    }

    public boolean isStringType() {
        return "string".equals(this.code) || "text".equals(this.code);
    }

    public boolean isNumberType() {
        return "number".equals(this.code);
    }

    public boolean isBooleanType() {
        return "boolean".equals(this.code);
    }

    public boolean isComplexType() {
        return "json".equals(this.code) || "array".equals(this.code);
    }

    public boolean isSensitive() {
        return "password".equals(this.code);
    }

    @Override
    public String toString() {
        return "ConfigType{" +
                "code='" + code + '\'' +
                ", description='" + description + '\'' +
                '}';
    }
}
