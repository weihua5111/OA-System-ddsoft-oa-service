package org.flowengine.crm.domain.enums;

/**
 * CRM 单据域（BP-04）。
 *
 * <p>20261104-chenweihua：六个单据域共用一套「详情端点 + 动作策略 + 流水」的基础设施，
 * 但各自的状态机不同（审批型：订单 / 回款 / 退款 / 报销；
 * 流程型：工单 / 任务）。本枚举是那套基础设施的路由键：
 * <b>code 同时用作审批轨迹表的 biz_type</b>，与 {@link ApprovalBizTypeEnum} 同码，
 * 免得同一张单在审批单和轨迹表里用两个名字。
 */
public enum CrmDocDomainEnum {

    /** 订单（审批型） */
    ORDER("order", "订单"),
    /** 回款单（审批型） */
    PAYMENT("payment", "回款单"),
    /** 退款单（审批型） */
    REFUND("refund", "退款单"),
    /** 报销单（审批型） */
    REIMBURSEMENT("reimbursement", "报销单"),
    /** 工单（流程型） */
    WORK_ORDER("work_order", "工单"),
    /** 任务（流程型） */
    TASK("task", "任务");

    private final String code;
    private final String label;

    CrmDocDomainEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null */
    public static CrmDocDomainEnum ofCode(String code) {
        for (CrmDocDomainEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    /** 是否审批型单据：这类单据才有审批单、审批轨迹与审批类动作 */
    public boolean isApprovalType() {
        return this == ORDER || this == PAYMENT || this == REFUND || this == REIMBURSEMENT;
    }

    /**
     * 状态码 → 状态中文。
     *
     * <p>20261104-chenweihua：详情端点要给前端一个 statusLabel，
     * 但文案得跟各域自己的状态枚举一致 —— 订单用 OrderStatusEnum、
     * 财务三单据用 FinanceApprovalStatusEnum、工单与任务各有自己的。
     * 在这里按域分发，是为了让「文案在哪定义」这件事只有一个答案。
     *
     * @param status 状态码
     * @return 状态中文；状态码不认识时返回原值（不编一个看起来像模像样的文案）
     */
    public String statusLabel(String status) {
        if (status == null) {
            return null;
        }
        return switch (this) {
            case ORDER -> {
                OrderStatusEnum statusEnum = OrderStatusEnum.ofCode(status);
                yield statusEnum == null ? status : statusEnum.getLabel();
            }
            case PAYMENT, REFUND, REIMBURSEMENT -> {
                FinanceApprovalStatusEnum statusEnum = FinanceApprovalStatusEnum.ofCode(status);
                yield statusEnum == null ? status : statusEnum.getLabel();
            }
            case WORK_ORDER -> {
                WorkOrderStatusEnum statusEnum = WorkOrderStatusEnum.ofCode(status);
                yield statusEnum == null ? status : statusEnum.getLabel();
            }
            case TASK -> {
                TaskStatusEnum statusEnum = TaskStatusEnum.ofCode(status);
                yield statusEnum == null ? status : statusEnum.getLabel();
            }
        };
    }
}
