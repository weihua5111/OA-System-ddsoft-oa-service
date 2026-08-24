package org.flowengine.workflow.domain.enums;

import lombok.Getter;

import java.util.Arrays;
import java.util.List;

/**
 * 紧急程度枚举
 * 用于流程实例的紧急程度管理
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Getter
public enum WorkflowUrgencyLevelEnum {

    // 紧急程度级别
    GENERAL("general", "普通", 0),
    URGENT("urgent", "紧急", 1),
    VERY_URGENT("very_urgent", "非常紧急", 2);

    private final String code;
    private final String description;
    private final Integer priority;

    // 供Controller使用的列表
    public static final List<WorkflowUrgencyLevelEnum> EXTENSIBLE_VALUES = Arrays.asList(values());

    WorkflowUrgencyLevelEnum(String code, String description, Integer priority) {
        this.code = code;
        this.description = description;
        this.priority = priority;
    }

    /**
     * 根据编码获取枚举
     */
    public static WorkflowUrgencyLevelEnum getByCode(String code) {
        if (code == null || code.isBlank()) {
            return GENERAL;
        }
        for (WorkflowUrgencyLevelEnum level : values()) {
            if (level.code.equalsIgnoreCase(code) || level.name().equalsIgnoreCase(code)) {
                return level;
            }
        }
        // 兼容中文描述
        for (WorkflowUrgencyLevelEnum level : values()) {
            if (level.description.equals(code)) {
                return level;
            }
        }
        return GENERAL;
    }

    /**
     * 是否比另一个紧急程度更高
     */
    public boolean isHigherThan(WorkflowUrgencyLevelEnum other) {
        return this.priority > other.priority;
    }

    /**
     * 获取办理时限因子（用于计算剩余办理时间）
     * 普通: 1.0, 紧急: 0.7, 非常紧急: 0.5
     */
    public double getTimeLimitFactor() {
        return switch (this) {
            case GENERAL -> 1.0;
            case URGENT -> 0.7;
            case VERY_URGENT -> 0.5;
        };
    }
}
