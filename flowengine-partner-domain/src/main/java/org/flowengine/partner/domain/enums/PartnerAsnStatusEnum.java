package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 到货通知单 ASN 状态（契约 02 卷 §2.3，真源 demo/fulfillment.ts Asn.status）。
 */
@Getter
public enum PartnerAsnStatusEnum {

    IN_TRANSIT("in_transit", "在途"),
    ARRIVED("arrived", "已到货"),
    RECEIVED("received", "已收货"),
    REJECTED("rejected", "已拒收");

    private final String code;
    private final String label;

    PartnerAsnStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerAsnStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerAsnStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }
}
