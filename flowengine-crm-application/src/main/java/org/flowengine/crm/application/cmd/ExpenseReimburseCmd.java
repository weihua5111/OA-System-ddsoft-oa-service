package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 费用关联报销单命令。
 * 20261026-chenweihua：独立成命令对象而不是复用报销单命令 ——
 * 这个动作只改「费用挂到哪张报销单」，与报销单本身的字段无关。
 */
@Data
public class ExpenseReimburseCmd {

    /** 关联的报销单 id */
    private Long reimbursementId;
}
