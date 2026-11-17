package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 商机里程碑状态（契约 05 卷 §5.2 / 附录 A.100.9，opportunity.ts Milestone）。
 * 20261116-chenweihua：pending / done 两值；
 * 与 02 卷交付里程碑 PartnerMilestoneStatusEnum（pending/doing/done/delayed）是两套形状，不复用。
 */
@Getter
public enum PartnerOppMilestoneStatusEnum {

    PENDING("pending", "待完成"),
    DONE("done", "已完成");

    private final String code;
    private final String label;

    PartnerOppMilestoneStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerOppMilestoneStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerOppMilestoneStatusEnum item : values()) {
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
