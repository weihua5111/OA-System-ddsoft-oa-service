package org.flowengine.crm.domain.enums;

/**
 * CRM 审批轨迹动作（BP-04）。
 *
 * <p>20261104-chenweihua：轨迹表里记的是「**动作**」，与
 * {@link ApprovalActionEnum} 记的是「**审批结果**」不是一回事：
 * <ul>
 *   <li>{@code ApprovalActionEnum} 是 approve 接口的入参取值，
 *       只有 approved / rejected / returned 三种 —— 它描述的是「结果落在哪个状态」；</li>
 *   <li>本枚举描述的是「发生了什么动作」：提交、通过、否决、驳回、撤销、转他人审批，
 *       结果型的三种在这里各自对应一个动作，另加 submit / revoke / transfer 三个非结果动作。</li>
 * </ul>
 *
 * <p>分开是因为「撤销」不是审批结果（申请人撤回，与审批人的裁决不是一回事），
 * 把它塞进 approve 的 result 里，审计时就说不清「谁做的决定」。
 */
public enum CrmFlowActionEnum {

    /** 提交审批 */
    SUBMIT("submit", "提交审批"),
    /** 审批通过 */
    APPROVE("approve", "审批通过"),
    /** 审批否决 */
    REJECT("reject", "审批否决"),
    /** 驳回审批 */
    RETURN("return", "驳回审批"),
    /** 撤销审批 */
    REVOKE("revoke", "撤销审批"),
    /** 转他人审批 */
    TRANSFER("transfer", "转他人审批"),

    /**
     * 完结工单。
     *
     * <p>20261104-chenweihua：工单 / 任务不是审批型单据，没有审批单也没有审批轨迹，
     * 但它们同样需要一条「谁在什么时候把单子推到哪一步」的流水 ——
     * 原型的工单详情与任务详情都有动态区，此前只能写死文案。
     * 所以这张流水表既是审批轨迹，也是流程型单据的操作轨迹。
     */
    FINISH("finish", "完结工单"),
    /** 退回工单 */
    RETURN_ORDER("return_order", "退回工单"),
    /** 转他人处理（工单） */
    TRANSFER_HANDLER("transfer_handler", "转他人处理"),
    /** 完成任务 */
    TASK_FINISH("task_finish", "完成任务"),
    /** 未能完成（任务） */
    TASK_UNFINISH("task_unfinish", "未能完成"),
    /** 取消任务 */
    TASK_CANCEL("task_cancel", "取消任务"),
    /** 开始处理（任务） */
    TASK_START("task_start", "开始处理");

    private final String code;
    private final String label;

    CrmFlowActionEnum(String code, String label) {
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
    public static CrmFlowActionEnum ofCode(String code) {
        for (CrmFlowActionEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
