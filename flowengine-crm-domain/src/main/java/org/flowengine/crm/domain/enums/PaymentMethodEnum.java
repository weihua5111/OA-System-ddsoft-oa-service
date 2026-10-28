package org.flowengine.crm.domain.enums;

/**
 * 回款方式。
 * 20261026-chenweihua：取值来自契约 §3.7，收款方式决定财务对账口径，
 * 枚举集中在此避免各端各写字符串。
 */
public enum PaymentMethodEnum {

    /** 转账 */
    TRANSFER("transfer", "转账"),
    /** 现金 */
    CASH("cash", "现金"),
    /** 支票 */
    CHECK("check", "支票"),
    /** 其它 */
    OTHER("other", "其它");

    private final String code;
    private final String label;

    PaymentMethodEnum(String code, String label) {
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
    public static PaymentMethodEnum ofCode(String code) {
        for (PaymentMethodEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
