package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 伙伴间关系类型（契约 01 卷 §1.5 partner_relation_type）。
 * 20261115-chenweihua：relation.relationType 取值收敛到此枚举，后端不得另立同义值。
 */
@Getter
public enum PartnerRelationTypeEnum {

    EQUITY("equity", "股权关联"),
    PARENT_CHILD("parent_child", "母子公司"),
    SAME_LEGAL("same_legal", "同一法人"),
    OTHER("other", "其他");

    private final String code;
    private final String label;

    PartnerRelationTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerRelationTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRelationTypeEnum item : values()) {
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
