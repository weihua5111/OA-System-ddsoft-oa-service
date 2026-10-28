package org.flowengine.crm.domain.enums;

/**
 * 业绩目标指标。
 * 20261026-chenweihua：指标决定这条目标比的是金额还是数量 ——
 * 金额型指标看目标金额，数量型指标看目标数量。
 * 判定口径放在枚举上而不是散在各个服务里，少写一处判断就会拿错列算完成率，
 * 而完成率算错时界面上完全看不出异常，只表现为「业绩看板不准」。
 */
public enum TargetMetricEnum {

    /** 成交金额：比目标金额 */
    AMOUNT("amount", "成交金额"),
    /** 新增客户：比目标数量 */
    CUSTOMER("customer", "新增客户"),
    /** 新增商机：比目标数量 */
    OPPORTUNITY("opportunity", "新增商机"),
    /** 跟进次数：比目标数量 */
    FOLLOWUP("followup", "跟进次数");

    private final String code;
    private final String label;

    TargetMetricEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 该指标是否比金额目标 */
    public boolean usesAmount() {
        return this == AMOUNT;
    }

    /** 该指标是否比数量目标 */
    public boolean usesCount() {
        return this != AMOUNT;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static TargetMetricEnum ofCode(String code) {
        for (TargetMetricEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
