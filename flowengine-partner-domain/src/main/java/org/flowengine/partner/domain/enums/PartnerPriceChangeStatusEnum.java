package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 价格变更状态（契约 03 卷 §3.6 partner_price_change_status）。
 * 20261116-chenweihua：四值含 implemented —— demo 审批只产出 approved/rejected，
 * implemented 为契约预留值（服务不产出，迁移 29 字典已注明），枚举一并收敛防止前端另传。
 */
@Getter
public enum PartnerPriceChangeStatusEnum {

    PENDING("pending", "待审批"),
    APPROVED("approved", "已通过"),
    REJECTED("rejected", "已驳回"),
    IMPLEMENTED("implemented", "已回写");

    private final String code;
    private final String label;

    PartnerPriceChangeStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPriceChangeStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPriceChangeStatusEnum item : values()) {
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