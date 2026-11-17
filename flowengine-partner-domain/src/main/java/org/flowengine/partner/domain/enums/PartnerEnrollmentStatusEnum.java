package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 门户课程报名状态（契约 05 卷 §5.6 / 附录 A.100.14，portal.ts EnrollmentStatus）。
 * 20261116-chenweihua：enrolled 学习中 → completed 已结业（满 100% 自动）；
 * enrolled 超 90 天未完成 → expired 已过期（推进时惰性判定）。
 */
@Getter
public enum PartnerEnrollmentStatusEnum {

    ENROLLED("enrolled", "学习中"),
    COMPLETED("completed", "已完成"),
    EXPIRED("expired", "已过期");

    private final String code;
    private final String label;

    PartnerEnrollmentStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerEnrollmentStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerEnrollmentStatusEnum item : values()) {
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
        PartnerEnrollmentStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}
