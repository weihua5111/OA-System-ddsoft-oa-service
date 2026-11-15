package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 样品验证状态（契约 02 卷 §2.5，真源 demo/sample.ts SampleStatus）。
 * 待验收 → 验证中 → 合格 / 不合格（异常出口：已取消）；不合格可重新送检（round+1）。
 */
@Getter
public enum PartnerSampleStatusEnum {

    SUBMITTED("submitted", "待验收"),
    TESTING("testing", "验证中"),
    PASSED("passed", "合格"),
    FAILED("failed", "不合格"),
    CANCELLED("cancelled", "已取消");

    private final String code;
    private final String label;

    PartnerSampleStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerSampleStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSampleStatusEnum item : values()) {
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
        PartnerSampleStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}