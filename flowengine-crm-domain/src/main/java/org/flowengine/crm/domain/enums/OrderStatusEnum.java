package org.flowengine.crm.domain.enums;

/**
 * 订单审批状态。
 * 20261026-chenweihua：与审批单的 status 同码，订单状态与审批单状态必须一致，
 * 同码让「两边一致」不需要额外维护映射表，也杜绝了映射表漏维护导致的状态漂移。
 */
public enum OrderStatusEnum {

    /** 未提交 */
    UNSUBMITTED("unsubmitted", "未提交"),
    /** 审批中 */
    APPROVING("approving", "审批中"),
    /** 已通过 */
    APPROVED("approved", "已通过"),
    /** 已撤销 */
    REVOKED("revoked", "已撤销"),
    /** 被否决 */
    REJECTED("rejected", "被否决"),
    /** 被驳回 */
    RETURNED("returned", "被驳回");

    private final String code;
    private final String label;

    OrderStatusEnum(String code, String label) {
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
    public static OrderStatusEnum ofCode(String code) {
        for (OrderStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 审批结果 → 订单状态。
     * 20261026-chenweihua：只接受四个终态，approving 不是结果。
     * 返回 null 表示这个审批结果没有对应的订单状态，调用方据此报错，
     * 而不是默默把订单留在原状态 —— 那会造出「审批已结束、订单还在审批中」的分裂数据。
     *
     * @param approvalStatus 审批单状态编码
     * @return 对应的订单状态枚举，无对应时返回 null
     */
    public static OrderStatusEnum ofApprovalResult(String approvalStatus) {
        if (APPROVED.getCode().equals(approvalStatus)) {
            return APPROVED;
        }
        if (REJECTED.getCode().equals(approvalStatus)) {
            return REJECTED;
        }
        if (RETURNED.getCode().equals(approvalStatus)) {
            return RETURNED;
        }
        if (REVOKED.getCode().equals(approvalStatus)) {
            return REVOKED;
        }
        return null;
    }

    /** 是否处于审批进行中：只有审批中才允许审批 / 撤销 */
    public boolean isApproving() {
        return this == APPROVING;
    }
}
