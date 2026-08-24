package org.flowengine.workflow.common.enums;

/**
 * 数据操作值类型枚举
 */
public enum ValueTypeEnum {

    CONSTANT("CONSTANT", "常量值"),
    EXPRESSION("EXPRESSION", "表达式"),
    FORM_FIELD("FORM_FIELD", "表单字段"),
    VARIABLE("VARIABLE", "流程变量"),
    AUTO_INCREMENT("AUTO_INCREMENT", "自动递增"),
    DATE_NOW("DATE_NOW", "当前日期"),
    DATETIME_NOW("DATETIME_NOW", "当前时间");

    private final String code;
    private final String desc;

    ValueTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static ValueTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (ValueTypeEnum type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}
