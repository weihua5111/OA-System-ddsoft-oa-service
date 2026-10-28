package org.flowengine.crm.domain.enums;

import java.util.Arrays;

/**
 * CRM 工单优先级。
 * 20261026-chenweihua：优先级除了展示还要参与列表默认排序（urgent → high → normal → low），
 * 顺序必须固定，所以用枚举的声明顺序表达优先级高低而不是在 SQL 里写一串 CASE。
 */
public enum WorkOrderPriorityEnum {

    /** 低 */
    LOW("low", "低"),
    /** 普通 */
    NORMAL("normal", "普通"),
    /** 高 */
    HIGH("high", "高"),
    /** 紧急 */
    URGENT("urgent", "紧急");

    private final String code;
    private final String label;

    WorkOrderPriorityEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static WorkOrderPriorityEnum ofCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
