package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 交付里程碑状态（契约 02 卷 §2.3，真源 demo/fulfillment.ts DeliveryMilestone.status）。
 */
@Getter
public enum PartnerMilestoneStatusEnum {

    PENDING("pending", "未开始"),
    DOING("doing", "进行中"),
    DONE("done", "已完成"),
    DELAYED("delayed", "已延期");

    private final String code;
    private final String label;

    PartnerMilestoneStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerMilestoneStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerMilestoneStatusEnum item : values()) {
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
