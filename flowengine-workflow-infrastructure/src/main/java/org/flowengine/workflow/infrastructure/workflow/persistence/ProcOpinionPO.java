package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程意见持久化对象 - 对应 fe_wf_opinion 表。
 *
 * <p>对应列与 RuoYi-Vue-Plus 旧版一致：result / opinion / create_time / task_id
 * 等字段已通过 {@code V20260625__fe_wf_opinion_upgrade.sql} 补齐到生产表。</p>
 */
@Data
@TableName("fe_wf_opinion")
public class ProcOpinionPO {

    @TableId(type = IdType.ASSIGN_ID)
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

    /** 办理人用户ID（兼容新字段） */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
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
