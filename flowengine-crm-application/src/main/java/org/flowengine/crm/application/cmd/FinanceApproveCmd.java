package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 财务单据审批结果命令。
 * 20261026-chenweihua：回款单、退款单、报销单三处的审批入参形状完全一致，
 * 共用一个命令对象，避免三个接口对同一个审批动作有三套字段名。
 */
@Data
public class FinanceApproveCmd {

    /** 审批结果：approved 通过 / rejected 否决 / returned 驳回 / revoked 撤销 */
    private String result;

    /** 审批意见 */
    private String remark;
}
