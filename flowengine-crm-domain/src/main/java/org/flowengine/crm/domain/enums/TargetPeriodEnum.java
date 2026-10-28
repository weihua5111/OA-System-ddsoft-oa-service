package org.flowengine.crm.domain.enums;

/**
 * 业绩目标周期。
 * 20261026-chenweihua：周期决定目标落在哪一段时间，也决定「月份」与「季度」两列哪个有效 ——
 * 月目标用月份、季目标用季度、年目标两者都为 0。
 * 两列同时有效就会出现「这条目标到底算 5 月还是算第二季度」的歧义，按周期汇总的完成率随之算不准。
 */
public enum TargetPeriodEnum {

    /** 月目标：月份列有效，季度列必须为 0 */
    MONTH("month", "月"),
    /** 季目标：季度列有效，月份列必须为 0 */
    QUARTER("quarter", "季"),
    /** 年目标：月份与季度两列都为 0 */
    YEAR("year", "年");

    private final String code;
    private final String label;

    TargetPeriodEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 该周期是否需要月份列 */
    public boolean requiresMonth() {
        return this == MONTH;
    }

    /** 该周期是否需要季度列 */
    public boolean requiresQuarter() {
        return this == QUARTER;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static TargetPeriodEnum ofCode(String code) {
        for (TargetPeriodEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
