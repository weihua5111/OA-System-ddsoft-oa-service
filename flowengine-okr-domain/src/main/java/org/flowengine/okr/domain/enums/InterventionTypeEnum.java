package org.flowengine.okr.domain.enums;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 中期干预的三选一决策（方案 §4 M5 第 3 项「三选一强制决策」）。
 * 20261010-chenweihua：为什么强制「三选一」而不是允许「继续观察」——
 * 中期干预点（第 6 周）存在的意义就是在还来得及的时候做一次取舍。
 * 若允许「继续观察」作为选项，它必然成为默认选项，干预点就退化为一次点击仪式。
 *
 * <p>三个选项覆盖了现实中所有可行路径：
 * <ul>
 *   <li>{@link #ADJUST_TARGET} 承认原目标不现实，调整目标值（诚实但不失责）</li>
 *   <li>{@link #ADJUST_RESOURCE} 目标不动，追加人/钱/时间（承诺但需付代价）</li>
 *   <li>{@link #ABANDON} 明确放弃，腾出资源做别的（止损，必须留原因）</li>
 * </ul>
 * 没有第四个选项，因为除此之外的选择都等于「什么都不做」，而什么都不做正是本机制要防的。
 */
public enum InterventionTypeEnum {

    /** 调整目标（下调目标值，需说明调整依据） */
    ADJUST_TARGET("adjust_target", "调整目标"),
    /** 调整资源（追加人力/预算/时间） */
    ADJUST_RESOURCE("adjust_resource", "调整资源"),
    /** 放弃（必须说明原因） */
    ABANDON("abandon", "放弃");

    private final String code;
    private final String label;

    InterventionTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    @JsonValue
    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 是否会导致 KR 终止。
     * 20261010-chenweihua：只有 ABANDON 终止——区分这个是为了让调用方
     * 只在真正放弃时才去改 KR 状态，调整目标/资源不应动状态。
     */
    public boolean isTerminal() {
        return this == ABANDON;
    }

    public static InterventionTypeEnum ofCode(String code) {
        for (InterventionTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
