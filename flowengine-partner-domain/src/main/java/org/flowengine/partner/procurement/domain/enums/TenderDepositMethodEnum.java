package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 保证金缴纳方式（契约 06 卷 §6.2，字典 tender_deposit_method）。
 * 20261117-chenweihua：真源 demo/procurement.ts depositMethodLabel。
 */
@Getter
public enum TenderDepositMethodEnum {

    CASH("cash", "现金"),
    TRANSFER("transfer", "银行转账"),
    GUARANTEE("guarantee", "银行保函"),
    INSURANCE("insurance", "保险保单");

    private final String code;
    private final String label;

    TenderDepositMethodEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderDepositMethodEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderDepositMethodEnum item : values()) {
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
        TenderDepositMethodEnum item = of(code);
        return item == null ? code : item.label;
    }
}