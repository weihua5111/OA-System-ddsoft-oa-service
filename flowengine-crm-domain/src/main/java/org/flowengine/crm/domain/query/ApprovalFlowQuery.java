package org.flowengine.crm.domain.query;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * CRM 审批轨迹查询条件（BP-04）。
 *
 * <p>20261104-chenweihua：单据详情页的动态区要按单据取整条轨迹，
 * 导出与统计也会按审批单取某一次提交的全过程。
 */
@Data
public class ApprovalFlowQuery {

    /** 审批单 id（精确） */
    private Long approvalId;

    /** 业务类型：order / payment / refund / reimbursement / work_order / task */
    private String bizType;

    /** 业务单据 id（精确） */
    private Long bizId;

    /** 动作（精确） */
    private String action;

    /** 起始时间（含） */
    private LocalDateTime timeStart;

    /** 截止时间（含） */
    private LocalDateTime timeEnd;
}
