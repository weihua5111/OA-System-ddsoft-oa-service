package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 站内信分类（契约 05 卷 §5.9 专项族 notify，字典 message_category）。
 * 20261116-chenweihua：真源 demo/notify.ts MessageCategory / messageCategoryLabel。
 */
@Getter
public enum PartnerMessageCategoryEnum {

    SYSTEM("system", "系统公告"),
    APPROVAL("approval", "审批提醒"),
    EXPIRY("expiry", "到期提醒"),
    RISK("risk", "风险预警"),
    PERFORMANCE("performance", "绩效提醒"),
    BIZ("biz", "业务动态");

    private final String code;
    private final String label;

    PartnerMessageCategoryEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerMessageCategoryEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerMessageCategoryEnum item : values()) {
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
        PartnerMessageCategoryEnum item = of(code);
        return item == null ? code : item.label;
    }
}