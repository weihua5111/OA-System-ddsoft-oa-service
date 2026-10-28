package org.flowengine.crm.domain.enums;

import java.util.Arrays;
import java.util.List;

/**
 * CRM 日程状态机。
 * 20261026-chenweihua：日程与任务状态取值高度相似但流转规则不同，
 * 这里单独建枚举而不是复用任务状态：日程没有「未完成」态，
 * 且 cancelled 之后不能再被拉回执行中（日程取消＝这次会不开了）。
 */
public enum ScheduleStatusEnum {

    /** 未开始 */
    NOT_STARTED("not_started", "未开始"),
    /** 执行中 */
    DOING("doing", "执行中"),
    /** 已超时 */
    TIMEOUT("timeout", "已超时"),
    /** 已结束 */
    FINISHED("finished", "已结束"),
    /** 已取消 */
    CANCELLED("cancelled", "已取消");

    private final String code;
    private final String label;

    ScheduleStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ScheduleStatusEnum ofCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }

    public boolean canTransitionTo(ScheduleStatusEnum target) {
        if (target == null || target == this) {
            return false;
        }
        return allowedTargets().contains(target);
    }

    /** 当前状态允许流转到的目标状态集合 */
    public List<ScheduleStatusEnum> allowedTargets() {
        return switch (this) {
            case NOT_STARTED -> List.of(DOING, FINISHED, TIMEOUT, CANCELLED);
            case DOING -> List.of(FINISHED, TIMEOUT, CANCELLED);
            case TIMEOUT -> List.of(DOING, FINISHED, CANCELLED);
            case FINISHED -> List.of();
            case CANCELLED -> List.of();
        };
    }
}
