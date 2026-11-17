package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 定标与公示状态（契约 06 卷 §6.2，字典 tender_award_status）。
 * 20261117-chenweihua：真源 demo/procurement.ts awardStatusLabel。
 * approving→approved→notified→publicity→archived；objected 异议处理旁路。
 */
@Getter
public enum TenderAwardStatusEnum {

    APPROVING("approving", "待审批"),
    APPROVED("approved", "已批准"),
    NOTIFIED("notified", "已通知"),
    PUBLICITY("publicity", "公示中"),
    OBJECTED("objected", "异议处理中"),
    ARCHIVED("archived", "已归档");

    private final String code;
    private final String label;

    TenderAwardStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderAwardStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderAwardStatusEnum item : values()) {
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
        TenderAwardStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}