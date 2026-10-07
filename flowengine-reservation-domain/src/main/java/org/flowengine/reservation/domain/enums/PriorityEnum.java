package org.flowengine.reservation.domain.enums;

/**
 * 工单优先级枚举
 * 20261007-chenweihua：依据功能方案 §4.7.4 定义，SLA 策略按优先级分档。
 *
 * <p>P1 最高、P4 最低。多条优先级判定规则同时命中时取最严重者（P 值最小），
 * 原因见 PriorityJudgeService 的实现注释。
 */
public enum PriorityEnum {

    P1("P1", 1, "紧急"),
    P2("P2", 2, "高"),
    P3("P3", 3, "中"),
    P4("P4", 4, "低");

    private final String code;
    private final int weight;
    private final String label;

    PriorityEnum(String code, int weight, String label) {
        this.code = code;
        this.weight = weight;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    /** 权重越小越严重，用于多规则命中取最严 */
    public int getWeight() {
        return weight;
    }

    public String getLabel() {
        return label;
    }

    public static PriorityEnum ofCode(String code) {
        for (PriorityEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        // 未配置判定规则时按中优先级兜底，保证 SLA 策略有档位可查
        return P3;
    }

    /** 取两者中更严重的一个 */
    public static PriorityEnum moreSevere(PriorityEnum a, PriorityEnum b) {
        return a.getWeight() <= b.getWeight() ? a : b;
    }
}