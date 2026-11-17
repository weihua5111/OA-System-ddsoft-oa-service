package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 投标状态（契约 06 卷 §6.2，字典 tender_bid_status）。
 * 20261117-chenweihua：真源 demo/procurement.ts bidStatusLabel。
 * draft→encrypted→submitted→opened；withdrawn 撤回、rejected 逾期拒收、disqualified 废标。
 */
@Getter
public enum TenderBidStatusEnum {

    DRAFT("draft", "编制中"),
    ENCRYPTED("encrypted", "已加密"),
    SUBMITTED("submitted", "已递交"),
    OPENED("opened", "已开标"),
    WITHDRAWN("withdrawn", "已撤回"),
    REJECTED("rejected", "逾期拒收"),
    DISQUALIFIED("disqualified", "已废标");

    private final String code;
    private final String label;

    TenderBidStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderBidStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderBidStatusEnum item : values()) {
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
        TenderBidStatusEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 有效投标（submitted/opened，参与唱标与评标） */
    public static boolean isActive(String code) {
        return SUBMITTED.code.equals(code) || OPENED.code.equals(code);
    }
}