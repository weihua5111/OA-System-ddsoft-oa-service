package org.flowengine.crm.domain.enums;

/**
 * 财务单据审批状态。
 * 20261026-chenweihua：回款单、退款单、报销单三张表的 status 取值完全一致（契约 §3.6/§3.7），
 * 共用一个枚举而不是各表各写一套 —— 审批单 fe_crm_approval 的 status 也用同一套取值，
 * 单据与审批单必须能逐字对齐才能同步状态。
 */
public enum FinanceApprovalStatusEnum {

    /**
     * 未提交（草稿）。
     * 20261026-chenweihua：回款 / 退款 / 报销的状态机「同订单审批模式」，
     * 而订单有「未提交（草稿）」态 —— 财务三张表没有这一态时，
     * 「审批中」被同时当成草稿和待审批用，列表里看不出单子到底提交没提交。
     */
    UNSUBMITTED("unsubmitted", "未提交"),
    /** 审批中 */
    APPROVING("approving", "审批中"),
    /** 已通过 */
    APPROVED("approved", "已通过"),
    /** 被否决 */
    REJECTED("rejected", "被否决"),
    /** 已撤销 */
    REVOKED("revoked", "已撤销"),
    /** 被驳回 */
    RETURNED("returned", "被驳回");

    private final String code;
    private final String label;

    FinanceApprovalStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，取不到返回 null（非法审批结果由服务层转成业务异常） */
    public static FinanceApprovalStatusEnum ofCode(String code) {
        for (FinanceApprovalStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 是否允许编辑与删除。
     * 20261026-chenweihua：待审批与已通过不可改也不可删 ——
     * 待审批的单子还在别人的审批队列里，改了等于让审批人批的是另一份东西；
     * 已通过的单子是财务凭证，删掉之后计划金额与实收金额永久对不上。
     * 被否决 / 被驳回 / 已撤销的允许改回来重新提交。
     */
    public boolean isEditable() {
        return this == UNSUBMITTED || this == REJECTED || this == REVOKED || this == RETURNED;
    }

    /**
     * 是否允许提交审批。
     * 20261026-chenweihua：草稿与三种「没批过」的终态都能重新提交，
     * 审批中与已通过不在此列 —— 前者重复提交会造出并行的审批单，后者重来一遍等于抹掉已生效的凭证。
     */
    public boolean isSubmittable() {
        return isEditable();
    }
}
