package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 样品类别（契约 02 卷 §2.5 / 附录 A.100.13，真源 demo/sample.ts SampleCategory）。
 */
@Getter
public enum PartnerSampleCategoryEnum {

    MATERIAL("material", "原材料"),
    COMPONENT("component", "零部件"),
    FINISHED("finished", "成品"),
    PACKAGE("package", "包材");

    private final String code;
    private final String label;

    PartnerSampleCategoryEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerSampleCategoryEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSampleCategoryEnum item : values()) {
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
        PartnerSampleCategoryEnum item = of(code);
        return item == null ? code : item.label;
    }
}