package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 审批动作流水（BP-04）。
 *
 * <p>：一张单据在审批过程中会经历多次动作
 * （提交 → 1 级审批 → 转他人审批 → 2 级审批 → 通过 / 否决 / 驳回 / 撤销），
 * 而 {@link FeCrmApproval} 是一张单一条记录 ——
 * 审批一落定就把中间过程覆盖成终态，事后只剩「现在是什么状态」。
 *
 * <p>本实体就是那份过程：<b>一个动作一条</b>，带步序、动作、前后状态、操作人。
 * 单据详情页的「单据动态」区直接按 (biz_type, biz_id, step_no) 读它。
 *
 * <p><b>与 fe_crm_biz_change_log 不是同义表</b>：那张记的是「一个字段变了」
 * （change_field / old_value / new_value），本表记的是「审批流程走到了第几步」。
 * 形状不同、查询口径不同，各管各的。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>，表映射在 infrastructure 侧的
 * FeCrmApprovalFlowPO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmApprovalFlow implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 里按字符串输出，避免 JS number 丢精度后「按 id 查不到记录」 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 关联审批单 id（一张单多次提交时会有多条审批单） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long approvalId;

    /** 业务类型：order / payment / refund / reimbursement / work_order / task */
    private String bizType;

    /** 业务单据 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 步序：1 = 提交，2 = 1 级审批，3 = 2 级审批 … */
    private Integer stepNo;

    /** 步骤名：提交审批 / 1级审批 / 2级审批 */
    private String stepName;

    /** 动作：submit / approve / reject / return / revoke / transfer */
    private String action;

    /** 动作发生前的单据状态 */
    private String fromStatus;

    /** 动作发生后的单据状态 */
    private String toStatus;

    /** 操作人 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 操作人姓名（冗余列） */
    private String operatorName;

    /** 申请部门 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 审批意见 / 操作备注 */
    private String remark;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
