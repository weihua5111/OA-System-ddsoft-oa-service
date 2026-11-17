package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 专项商机阶段（契约 05 卷 §5.2 / 附录 A.100.9，opportunity.ts OppStage）。
 * 20261116-chenweihua：lead / qualified / proposal / negotiation / won / lost；
 * 推进链只含前四值（STAGE_FLOW），赢单/丢单走关闭动作。
 */
@Getter
public enum PartnerOppStageEnum {

    LEAD("lead", "线索"),
    QUALIFIED("qualified", "已验证"),
    PROPOSAL("proposal", "方案中"),
    NEGOTIATION("negotiation", "商务中"),
    WON("won", "赢单"),
    LOST("lost", "丢单");

    private final String code;
    private final String label;

    PartnerOppStageEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerOppStageEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerOppStageEnum item : values()) {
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
