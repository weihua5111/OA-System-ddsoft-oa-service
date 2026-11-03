package org.flowengine.crm.domain.enums;

/**
 * CRM 单据可执行动作（BP-04）。
 *
 * <p>20261104-chenweihua：原先「当前状态下能做什么」全部由前端按状态硬编码
 * —— 订单靠一张变体表（detailVariants.ts），工单和任务靠模板里的 v-if。
 * 前端算出来的东西**不是安全边界**：把状态猜错或直接调接口，服务端照样放行。
 *
 * <p>本枚举是服务端侧的「动作词表」：状态机允许哪些动作，由
 * {@link org.flowengine.crm.domain.support.CrmDocActionPolicy} 按域与状态算出，
 * 随单据详情端点一起下发；前端据此渲染按钮，服务端在动作端点上也用同一套规则拒绝非法动作。
 *
 * <p><b>动作码用下划线小写</b>，与 CRM 域既有码表（change_type / action_type）一致；
 * 前端自己维护一份码 → 文案映射表，不依赖后端下发文案。
 */
public enum CrmDocActionEnum {

    /** 编辑单据 */
    EDIT("edit", "编辑"),
    /** 提交审批 */
    SUBMIT("submit", "提交审批"),
    /** 审批通过 */
    APPROVE("approve", "审批通过"),
    /** 审批否决 */
    VETO("veto", "审批否决"),
    /** 驳回审批 */
    RETURN("return", "驳回审批"),
    /** 撤销审批（申请人撤回） */
    REVOKE("revoke", "撤销审批"),
    /** 转他人审批（1 级审批人转给 2 级） */
    TRANSFER_APPROVAL("transfer_approval", "转他人审批"),
    /** 转移负责人 */
    TRANSFER("transfer", "转移负责人"),
    /** 删除单据 */
    REMOVE("remove", "删除"),
    /** 写跟进 */
    ADD_FOLLOWUP("add_followup", "写跟进"),
    /** 新建任务 */
    ADD_TASK("add_task", "新建任务"),
    /** 新建工单 */
    ADD_WORK_ORDER("add_work_order", "新建工单"),
    /** 团队协作 */
    TEAM("team", "团队协作"),
    /** 完结（工单） */
    FINISH("finish", "完结"),
    /** 重新提交（工单被退回后回到待处理） */
    REOPEN("reopen", "重新提交"),
    /** 退回工单 */
    WORK_ORDER_RETURN("work_order_return", "退回工单"),
    /** 转他人处理（工单） */
    WORK_ORDER_TRANSFER("work_order_transfer", "转他人处理"),
    /** 取消（任务） */
    CANCEL("cancel", "取消"),
    /** 标记未完成（任务） */
    UNFINISH("unfinish", "标记未完成"),
    /** 开始处理（任务） */
    TASK_START("task_start", "开始处理");

    private final String code;
    private final String label;

    CrmDocActionEnum(String code, String label) {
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
    public static CrmDocActionEnum ofCode(String code) {
        for (CrmDocActionEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
