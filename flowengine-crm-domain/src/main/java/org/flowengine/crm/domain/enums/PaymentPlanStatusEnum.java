package org.flowengine.crm.domain.enums;

/**
 * 回款计划状态。
 * 20261026-chenweihua：状态取值来自契约 §3.7，回款金额累加后由本枚举决定落成 partial 还是 received，
 * 判定口径写在枚举上，避免各服务各写一遍比较表达式。
 */
public enum PaymentPlanStatusEnum {

    /** 待回款：尚未收到任何款项 */
    PENDING("pending", "待回款"),
    /** 部分回款：已回金额大于 0 但小于计划金额 */
    PARTIAL("partial", "部分回款"),
    /** 已回款：已回金额达到计划金额 */
    RECEIVED("received", "已回款"),
    /** 逾期：计划日期已过且仍未收齐（由逾期清单体现） */
    OVERDUE("overdue", "逾期");

    private final String code;
    private final String label;

    PaymentPlanStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，取不到返回 null（由调用方决定是报错还是忽略） */
    public static PaymentPlanStatusEnum ofCode(String code) {
        for (PaymentPlanStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
