package org.flowengine.crm.domain.enums;

/**
 * 发票类型。
 * 20261026-chenweihua：取值来自契约 §3.7，票种决定税率与是否需要抵扣，
 * 因此不允许前端随意传字符串。
 */
public enum InvoiceTypeEnum {

    /** 专用发票 */
    SPECIAL("special", "专用发票"),
    /** 普通发票 */
    NORMAL("normal", "普通发票"),
    /** 电子发票 */
    ELECTRONIC("electronic", "电子发票");

    private final String code;
    private final String label;

    InvoiceTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，取不到返回 null */
    public static InvoiceTypeEnum ofCode(String code) {
        for (InvoiceTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
