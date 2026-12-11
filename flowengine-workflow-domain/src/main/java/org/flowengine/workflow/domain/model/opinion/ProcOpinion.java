package org.flowengine.workflow.domain.model.opinion;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程意见领域模型（ProcOpinion 列集，对应 fe_wf_opinion 表）。
 *
 * <p>AD-002 第六批（ProcessInfoApplicationService 注入端口化）新增：
 * 按 ProcOpinionPO 字段集（含顺序与拼写）逐字平移，PO 不再出 infrastructure。
 *
 * <p><b>与 {@link Opinion} 刻意分立</b>：两者背后是同一张表的两套不同列集 Mapper
 * （OpinionMapper / ProcOpinionMapper），列集不可互换，不得合并到同一模型。
 *
 * <p>PO 上的 MyBatis-Plus 注解不带入领域；{@code userId} 在 PO 侧标记
 * {@code @TableField(exist = false)}（实表无此列，不参与 SQL 投影），
 * 这里保留同名内存字段以维持「读侧恒 null、写侧不落列」的既有口径。
 */
@Data
public class ProcOpinion {

    /** 主键（MP ASSIGN_ID 生成，插入时由存储端赋值） */
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 任务ID */
    private String taskId;

    /** 步骤ID */
    private String stepId;

    /** 步骤名称 */
    private String stepName;

    /** 核准人用户ID */
    private String approver;

    /** 核准人昵称 */
    private String approverName;

    /**
     * 办理人用户ID（兼容新字段）。
     * 实表无此列（旧结构遗留），不参与 SQL 投影——读侧恒 null，写侧不落列。
     */
    private String userId;

    /** 办理人昵称（兼容新字段） */
    private String userName;

    /** 办理类型（host-主办, agent-委托） */
    private String type;

    /** 核准意见 */
    private String opinion;

    /** 核准结果: approve-通过, reject-驳回, back-退回, transfer-转办, delegate-委托, cancel-取消 */
    private String result;

    /** 附件JSON */
    private String attachments;

    /** 核准时间 */
    private LocalDateTime approveTime;

    /** 节点类型 */
    private String nodeType;

    /** 任务类型 */
    private String taskType;

    /** 业务Key */
    private String businessKey;

    /** 业务类型 */
    private String businessType;

    /** 租户ID */
    private Long tenantId;

    /** 创建时间 */
    private LocalDateTime createTime;
}