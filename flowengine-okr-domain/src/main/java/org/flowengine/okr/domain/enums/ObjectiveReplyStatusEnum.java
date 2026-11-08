package org.flowengine.okr.domain.enums;

/**
 * 20261107-chenweihua
 * 目标回复的「完成情况」。
 *
 * <p>这是回复人对本次汇报所覆盖事项的主观结论，与目标自身的 status 是两套口径：
 * 目标 status 由服务端状态机流转，回复状态只描述这一次进展，不反写目标。
 */
public enum ObjectiveReplyStatusEnum {

    /** 未开始 */
    NOT_STARTED("not_started", "未开始"),
    /** 进行中 */
    IN_PROGRESS("in_progress", "进行中"),
    /** 已超时 */
    OVERDUE("overdue", "已超时"),
    /** 已完成 */
    COMPLETED("completed", "已完成");

    private final String code;
    private final String label;

    ObjectiveReplyStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 精确匹配；未知 code 返回 null，由调用方决定是报错还是给默认值 */
    public static ObjectiveReplyStatusEnum ofCodeOrNull(String code) {
        for (ObjectiveReplyStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
