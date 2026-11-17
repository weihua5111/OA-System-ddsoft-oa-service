package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接商机报备状态（契约 05 卷 §5.1 / 附录 A.44，business.ts DealReg）。
 * 20261116-chenweihua：protected / expired / conflict / won。
 */
@Getter
public enum PartnerDealRegStatusEnum {

    PROTECTED("protected", "保护中"),
    EXPIRED("expired", "已过期"),
    CONFLICT("conflict", "冲突"),
    WON("won", "已赢单");

    private final String code;
    private final String label;

    PartnerDealRegStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerDealRegStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerDealRegStatusEnum item : values()) {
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