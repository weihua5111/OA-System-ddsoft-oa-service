package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 服务工单分类（契约 05 卷 §5.4 / 附录 A.100.11，service.ts TicketCategory）。
 * 20261116-chenweihua：六值，与知识库条目分类同字典；create 防御性枚举校验（§5.13）。
 */
@Getter
public enum PartnerServiceTicketCategoryEnum {

    QUALITY("quality", "质量问题"),
    DELIVERY("delivery", "交付物流"),
    TECH("tech", "技术支持"),
    FINANCE("finance", "财务对账"),
    POLICY("policy", "政策咨询"),
    COMPLAINT("complaint", "投诉建议");

    private final String code;
    private final String label;

    PartnerServiceTicketCategoryEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerServiceTicketCategoryEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerServiceTicketCategoryEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    public static String labelOf(String code) {
        PartnerServiceTicketCategoryEnum item = of(code);
        return item == null ? code : item.label;
    }
}