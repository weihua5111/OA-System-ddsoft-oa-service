package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 门户注册申请状态（契约 05 卷 §5.6 专项族 identity，字典 register_status）。
 * 20261116-chenweihua：真源 demo/identity.ts RegisterRequest.status / 附录 A.100.15。
 * submitted 待审核 → approved 已通过 / rejected 已驳回；reviewing 审核中 / needs_fix 待补正（补正属 06 卷）。
 */
@Getter
public enum PartnerRegisterStatusEnum {

    SUBMITTED("submitted", "待审核"),
    REVIEWING("reviewing", "审核中"),
    APPROVED("approved", "已通过"),
    REJECTED("rejected", "已驳回"),
    NEEDS_FIX("needs_fix", "待补正");

    private final String code;
    private final String label;

    PartnerRegisterStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerRegisterStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRegisterStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 中文显示名；非法 code 原样返回 */
    public static String labelOf(String code) {
        PartnerRegisterStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}