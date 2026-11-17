package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 伙伴角色类型（契约 01 卷 §1.5 partner_role_type）。
 * 20261115-chenweihua：admission.roleType / invitation.roleType 取值收敛到此枚举。
 */
@Getter
public enum PartnerRoleTypeEnum {

    SUPPLIER("supplier", "供应商"),
    DEALER("dealer", "经销商"),
    SERVICE("service", "服务商"),
    AGENT("agent", "代理商"),
    ISV("isv", "ISV"),
    OUTSOURCER("outsourcer", "外包商"),
    STRATEGIC("strategic", "战略伙伴");

    private final String code;
    private final String label;

    PartnerRoleTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerRoleTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRoleTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 中文显示名；非法 code 原样返回（文案里至少能看出传了什么） */
    public static String labelOf(String code) {
        PartnerRoleTypeEnum item = of(code);
        return item == null ? code : item.label;
    }
}
