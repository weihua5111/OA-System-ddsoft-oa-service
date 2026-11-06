package org.flowengine.okr.domain.enums;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 第 6 周健康检查结论（方案 §4 M5 第 2 项）。
 * 20261010-chenweihua：三档而非打分——健康检查的出口是「要不要强制干预」，
 * 不是「健康度 73 分」。给分数会诱发排名，而排名会让下个周期的自查数据集体变好看。
 *
 * <p>三档的语义边界：
 * <ul>
 *   <li>{@link #HEALTHY} 进度不落后时间进度，且负责人未报风险</li>
 *   <li>{@link #ATTENTION} 轻微落后，或进度尚可但信心度有风险 —— 需关注，暂不强制</li>
 *   <li>{@link #CRITICAL} 明显落后，或进度与信心度双低 —— 触发三选一强制决策</li>
 * </ul>
 *
 * <p>20261106-chenweihua：{@code @JsonValue} 让 HTTP 出参写 code（{@code critical}）而非常量名
 * （{@code CRITICAL}）。本枚举会随 {@code InterventionItem.health} 直接下发，
 * 而同一条链路的入参（信心度、状态流转）收的都是小写 code —— 两边用两套词汇，
 * 前端就得在响应里认常量名、在请求里拼 code，是最容易接错的地方。
 */
public enum HealthCheckEnum {

    /** 健康 */
    HEALTHY("healthy", "健康"),
    /** 需关注 */
    ATTENTION("attention", "需关注"),
    /** 危险（触发强制干预） */
    CRITICAL("critical", "危险");

    private final String code;
    private final String label;

    HealthCheckEnum(String code, String label) {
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
     * 是否需要强制三选一决策。
     * 20261010-chenweihua：只有 CRITICAL 强制——把 ATTENTION 也纳入强制，
     * 会让「强制」这个动作失去分量，负责人开始走形式填决策，机制随即失效。
     */
    public boolean isMandatoryIntervention() {
        return this == CRITICAL;
    }

    public static HealthCheckEnum ofCode(String code) {
        for (HealthCheckEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        // 未知一律按健康：脏数据不应把整个风险看板刷红
        return HEALTHY;
    }
}
