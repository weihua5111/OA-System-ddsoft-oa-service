package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接联合商机阶段（契约 05 卷 §5.1 / 附录 A.48，business.ts JointOpp）。
 * 20261116-chenweihua：lead / proposal / negotiation / won / lost。
 */
@Getter
public enum PartnerJointOppStageEnum {

    LEAD("lead", "线索"),
    PROPOSAL("proposal", "方案"),
    NEGOTIATION("negotiation", "商务"),
    WON("won", "赢单"),
    LOST("lost", "丢单");

    private final String code;
    private final String label;

    PartnerJointOppStageEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerJointOppStageEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerJointOppStageEnum item : values()) {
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