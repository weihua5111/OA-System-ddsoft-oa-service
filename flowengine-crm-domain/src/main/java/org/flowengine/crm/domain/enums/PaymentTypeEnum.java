package org.flowengine.crm.domain.enums;

/**
 * 回款类型（BP-11）。
 * 20261030-chenweihua：全款 = 本笔回款金额 ≥ 订单总金额，部分回款 = 不足订单总金额。
 * 枚举集中在此避免各端各写字符串。
 */
public enum PaymentTypeEnum {

    /** 全款回款 */
    FULL("full", "全款"),
    /** 部分回款 */
    PARTIAL("partial", "部分回款");

    private final String code;
    private final String label;

    PaymentTypeEnum(String code, String label) {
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
    public static PaymentTypeEnum ofCode(String code) {
        for (PaymentTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
