package org.flowengine.reservation.domain.enums;

/**
 * 时段模型枚举
 * 20261007-chenweihua：依据功能方案 §4.2 定义，决定时段库存的生成方式与占用语义。
 */
public enum SlotModelEnum {

    /** 固定场次：按 sessions 配置的场次生成，每场独立容量，如活动分场次 */
    FIXED_SESSION("fixed_session", "固定场次"),
    /** 滚动时段：按 time_from/time_to + 间隔滚动切分，如门诊 30 分钟一档 */
    ROLLING("rolling", "滚动时段"),
    /** 号源：不分时刻，只按日期计总量，如政务大厅号源、报名 */
    DATE_ONLY("date_only", "号源");

    private final String code;
    private final String label;

    SlotModelEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }
}