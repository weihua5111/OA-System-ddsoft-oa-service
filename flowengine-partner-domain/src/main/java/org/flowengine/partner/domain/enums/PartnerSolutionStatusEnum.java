package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 联合方案状态（契约 05 卷 §5.2 / 附录 A.100.9，opportunity.ts SolutionStatus）。
 * 20261116-chenweihua：draft / reviewing / approved / rejected 从 demo；
 * 契约 §5.11 枚举表 submitted 为漂移值，不采用（见 §5.13）。create 直接 reviewing。
 */
@Getter
public enum PartnerSolutionStatusEnum {

    DRAFT("draft", "草稿"),
    REVIEWING("reviewing", "待审批"),
    APPROVED("approved", "已生效"),
    REJECTED("rejected", "已驳回");

    private final String code;
    private final String label;

    PartnerSolutionStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerSolutionStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSolutionStatusEnum item : values()) {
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
