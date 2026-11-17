package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 变更类型（契约 05 卷 §5.9 专项族 change，字典 change_type）。
 * 20261116-chenweihua：真源 demo/change.ts ChangeType / changeTypeLabel。
 * info 信息变更（basic/contact/qualification/address）；ecn 工程变更 ECN（process/material/drawing/package）。
 */
@Getter
public enum PartnerChangeTypeEnum {

    INFO("info", "信息变更"),
    ECN("ecn", "工程变更 ECN");

    private final String code;
    private final String label;

    PartnerChangeTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerChangeTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerChangeTypeEnum item : values()) {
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
        PartnerChangeTypeEnum item = of(code);
        return item == null ? code : item.label;
    }
}