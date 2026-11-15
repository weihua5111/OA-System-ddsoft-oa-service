package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 发票状态（契约 02 卷 §2.4，真源 demo/settlement.ts InvoiceStatus）。
 * 待匹配 → 已匹配 / 差异待处理 → 已挂账 → 已付款（异常出口：已退票）。
 */
@Getter
public enum PartnerInvoiceStatusEnum {

    PENDING("pending", "待匹配"),
    MATCHED("matched", "已匹配"),
    DIFF("diff", "差异待处理"),
    POSTED("posted", "已挂账"),
    RETURNED("returned", "已退票"),
    PAID("paid", "已付款");

    private final String code;
    private final String label;

    PartnerInvoiceStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerInvoiceStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerInvoiceStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    public static String labelOf(String code) {
        PartnerInvoiceStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}