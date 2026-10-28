package org.flowengine.crm.domain.enums;

/**
 * 订单付款状态。
 * 20261026-chenweihua：付款线独立于审批线 —— 审批通过的订单也可能先付定金，
 * 混进一个状态字段会让「审批通过」这个事实被后续回款动作冲掉。
 */
public enum OrderPayStatusEnum {

    /** 未付款 */
    UNPAID("unpaid", "未付款"),
    /** 部分付款 */
    PARTIAL("partial", "部分付款"),
    /** 已付款 */
    PAID("paid", "已付款");

    private final String code;
    private final String label;

    OrderPayStatusEnum(String code, String label) {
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
    public static OrderPayStatusEnum ofCode(String code) {
        for (OrderPayStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
