package org.flowengine.crm.domain.enums;

/**
 * 审批动作结果。
 * 20261026-chenweihua：审批接口的 result 入参只认这三个值 —— 通过 / 否决 / 驳回。
 * 撤销不在其中：撤销是申请人主动撤回，与审批人的裁决不是一回事，
 * 混进 result 会让「谁做的决定」在审计时说不清。
 */
public enum ApprovalActionEnum {

    /** 通过 */
    APPROVED("approved", "已通过"),
    /** 否决 */
    REJECTED("rejected", "被否决"),
    /** 驳回 */
    RETURNED("returned", "被驳回");

    private final String code;
    private final String label;

    ApprovalActionEnum(String code, String label) {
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
    public static ApprovalActionEnum ofCode(String code) {
        for (ApprovalActionEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
