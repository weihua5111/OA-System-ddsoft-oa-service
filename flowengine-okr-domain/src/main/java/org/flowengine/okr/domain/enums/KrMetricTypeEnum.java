package org.flowengine.okr.domain.enums;

/**
 * KR 指标类型。
 * 20261010-chenweihua：决定进度如何展示（方案 §4 M3「4 种指标类型」）。
 *
 * <p>里程碑型没有数值三值，只有「到 / 未到」两态，故进度展示与评分口径都与数值型不同，
 * 必须单独成类型而不能偷懒用 percent 代替（那样里程碑会被显示成 0/100 %）。
 */
public enum KrMetricTypeEnum {

    /** 数值型（营收 100 万、新增用户 5000） */
    NUMERIC("numeric", "数值"),
    /** 百分比型（转化率 30%） */
    PERCENT("percent", "百分比"),
    /** 里程碑型（按期上线、完成验收）——无数值三值 */
    MILESTONE("milestone", "里程碑"),
    /** 布尔型（是否完成某事件） */
    BOOLEAN("boolean", "是否");

    private final String code;
    private final String label;

    KrMetricTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static KrMetricTypeEnum ofCode(String code) {
        for (KrMetricTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return NUMERIC;
    }
}
