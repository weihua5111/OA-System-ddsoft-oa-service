package org.flowengine.crm.domain.enums;

import java.util.Arrays;
import java.util.List;

/**
 * CRM 任务状态机。
 * 20261026-chenweihua：任务多了 doing 中间态，
 * 因为「任务已被领走但还没做完」和「任务压根没人动」在管理上完全是两回事，
 * 合并成一个状态后逾期任务无法与未开始任务区分，主管看板会失真。
 *
 * <p>规则：not_started → doing → finished / unfinished / cancelled / timeout；
 * finished 与 cancelled 是终态；unfinished 与 timeout 不是终态，
 * 允许重新回到 doing —— 任务被判定没做完或已超时后仍然要能被继续做，
 * 不给回路的话这类任务就变成只能看不能动的死数据。
 */
public enum TaskStatusEnum {

    /** 未开始 */
    NOT_STARTED("not_started", "未开始"),
    /** 进行中 */
    DOING("doing", "进行中"),
    /** 已取消 */
    CANCELLED("cancelled", "已取消"),
    /** 已超时 */
    TIMEOUT("timeout", "已超时"),
    /** 已完成 */
    FINISHED("finished", "已完成"),
    /** 未完成 */
    UNFINISHED("unfinished", "未完成");

    private final String code;
    private final String label;

    TaskStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static TaskStatusEnum ofCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }

    public boolean canTransitionTo(TaskStatusEnum target) {
        if (target == null || target == this) {
            return false;
        }
        return allowedTargets().contains(target);
    }

    /** 当前状态允许流转到的目标状态集合 */
    public List<TaskStatusEnum> allowedTargets() {
        return switch (this) {
            case NOT_STARTED -> List.of(DOING, CANCELLED);
            case DOING -> List.of(FINISHED, UNFINISHED, CANCELLED, TIMEOUT);
            case UNFINISHED -> List.of(DOING, FINISHED, CANCELLED);
            case TIMEOUT -> List.of(DOING, FINISHED, CANCELLED);
            case FINISHED -> List.of();
            case CANCELLED -> List.of();
        };
    }

    /** 是否终态：finished / cancelled */
    public boolean isFinal() {
        return this == FINISHED || this == CANCELLED;
    }
}
