package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 报名状态（契约 06 卷 §6.2，字典 tender_registration_status）。
 * 20261117-chenweihua：真源 demo/procurement.ts registrationStatusLabel。
 * applied→qualifying→qualified/rejected。
 */
@Getter
public enum TenderRegistrationStatusEnum {

    APPLIED("applied", "已报名"),
    QUALIFYING("qualifying", "资格审核中"),
    QUALIFIED("qualified", "资格合格"),
    REJECTED("rejected", "资格不合格");

    private final String code;
    private final String label;

    TenderRegistrationStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderRegistrationStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderRegistrationStatusEnum item : values()) {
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
        TenderRegistrationStatusEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 待审报名（applied/qualifying，内部待办计数口径） */
    public static boolean isPending(String code) {
        return APPLIED.code.equals(code) || QUALIFYING.code.equals(code);
    }
}