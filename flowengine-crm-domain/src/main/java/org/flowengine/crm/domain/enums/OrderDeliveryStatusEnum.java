package org.flowengine.crm.domain.enums;

/**
 * 订单交付状态。
 * 20261026-chenweihua：交付线独立于审批线与付款线，
 * 「货已发出但款未到」是常态，把三者并成一个状态就无法表达这种中间态。
 */
public enum OrderDeliveryStatusEnum {

    /** 未交付 */
    UNDELIVERED("undelivered", "未交付"),
    /** 交付中 */
    DELIVERING("delivering", "交付中"),
    /** 已交付 */
    DELIVERED("delivered", "已交付");

    private final String code;
    private final String label;

    OrderDeliveryStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static OrderDeliveryStatusEnum ofCode(String code) {
        for (OrderDeliveryStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
