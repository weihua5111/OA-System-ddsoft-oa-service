package org.flowengine.crm.domain.enums;

/**
 * 审批单状态。
 * 20261026-chenweihua：终态四选一（通过 / 否决 / 驳回 / 撤销），加一个审批中。
 * 「否决」与「驳回」必须分开：否决是终局（这条单子不再回来），驳回是退回（改完可以重提），
 * 合成一个状态就没法表达「驳回后重新提交」这条业务规则。
 */
public enum ApprovalStatusEnum {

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

    ApprovalStatusEnum(String code, String label) {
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
    public static ApprovalStatusEnum ofCode(String code) {
        for (ApprovalStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    /** 是否处于审批进行中：只有审批中才允许审批 / 撤销 */
    public boolean isApproving() {
        return this == APPROVING;
    }
}
