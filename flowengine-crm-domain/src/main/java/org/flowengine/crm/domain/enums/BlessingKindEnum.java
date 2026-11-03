package org.flowengine.crm.domain.enums;

/**
 * 自动祝福配置类型（BP-07）。
 *
 * <p>20261102-chenweihua：原型《生日自动祝福功能设置》《节假日自动祝福功能设置》
 * 是两个页面，但表单字段几乎完全相同（只有「邮件标题」文案与变量说明里的
 * {年龄} / {节日名} 不同），所以后端用一张表 + 一列区分，不建两张表。
 *
 * <p>不建两张表的理由与短信/邮件模板分类同源：两张表就得分叉两套 CRUD、
 * 两套前端页面，而它们本来就是同一个东西。
 */
public enum BlessingKindEnum {

    /** 生日档 */
    BIRTHDAY("birthday", "生日"),
    /** 节假日档 */
    HOLIDAY("holiday", "节假日");

    private final String code;
    private final String label;

    BlessingKindEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static BlessingKindEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (BlessingKindEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
