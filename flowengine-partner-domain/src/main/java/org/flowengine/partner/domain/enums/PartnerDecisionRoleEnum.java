package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 联系人决策链角色（契约 01 卷 §1.5 partner_decision_role）。
 * 20261115-chenweihua：contact.decisionRole 取值收敛到此枚举，后端不得另立同义值。
 */
@Getter
public enum PartnerDecisionRoleEnum {

    DECISION("decision", "决策人"),
    USER("user", "使用人"),
    FINANCE("finance", "财务");

    private final String code;
    private final String label;

    PartnerDecisionRoleEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerDecisionRoleEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerDecisionRoleEnum item : values()) {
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