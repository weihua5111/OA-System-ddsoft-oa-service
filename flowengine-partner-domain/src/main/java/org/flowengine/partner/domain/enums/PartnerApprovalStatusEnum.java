package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 统一审批状态（契约 05 卷 §5.9 专项族 workflow，字典 approval_status）。
 * 20261116-chenweihua：真源 demo/workflow.ts ApprovalStatus / approvalStatusLabel / isOpenTask。
 * pending 待提交 / in_progress 审批中 为待办（isOpen）；approved/rejected/delegated/withdrawn 为已处理。
 */
@Getter
public enum PartnerApprovalStatusEnum {

    PENDING("pending", "待提交"),
    IN_PROGRESS("in_progress", "审批中"),
    APPROVED("approved", "已通过"),
    REJECTED("rejected", "已驳回"),
    DELEGATED("delegated", "已转办"),
    WITHDRAWN("withdrawn", "已撤回");

    private final String code;
    private final String label;

    PartnerApprovalStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerApprovalStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerApprovalStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 中文显示名；非法 code 原样返回 */
    public static String labelOf(String code) {
        PartnerApprovalStatusEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 是否仍需处理（demo isOpenTask）：待提交 / 审批中 */
    public boolean isOpen() {
        return this == PENDING || this == IN_PROGRESS;
    }
}