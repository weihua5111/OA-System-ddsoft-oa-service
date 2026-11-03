package org.flowengine.crm.domain.enums;

/**
 * 模板分类类型（BP-07）。
 *
 * <p>20261102-chenweihua：短信模板与邮件模板**共用一张分类表**，
 * 原型里两个《分类管理》面板是同构的（6 列 / 同一套表单），
 * 且分类名两边会重名（短信侧「祝福短信」、邮件侧也叫「祝福短信」），
 * 分成两张表就得维护两套 CRUD 与两套前端页面 —— 而它们本来就是同一个东西。
 *
 * <p>所以这里用一列 {@code category_type} 区分渠道，而不是两张表。
 */
public enum TemplateCategoryTypeEnum {

    /** 短信模板分类 */
    SMS("sms", "短信模板"),
    /** 邮件模板分类 */
    EMAIL("email", "邮件模板");

    private final String code;
    private final String label;

    TemplateCategoryTypeEnum(String code, String label) {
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
    public static TemplateCategoryTypeEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (TemplateCategoryTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
