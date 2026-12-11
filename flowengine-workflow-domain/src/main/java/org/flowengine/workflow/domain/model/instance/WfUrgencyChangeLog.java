package org.flowengine.workflow.domain.model.instance;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 紧急程度变更日志领域模型（对应 fe_wf_urgency_change_log 表）。
 *
 * <p>20261212-chenweihua：AD-002 第三批（UrgencyApplicationService 注入端口化）新增。
 * 按 WfUrgencyChangeLogPO 字段集（含顺序）平移到领域模型，PO 的 MyBatis-Plus 注解不带入领域。
 * 字段名/拼写逐字保留，不"顺手改正"。
 */
@Data
public class WfUrgencyChangeLog {

    /** 主键ID（MyBatis-Plus ASSIGN_ID 自动生成） */
    private Long id;

    /** 日志ID */
    private String logId;

    /** 流程实例ID */
    private String instId;

    /** 流程定义ID */
    private String procId;

    /** 流程定义Key */
    private String procKey;

    /** 原紧急程度编码 */
    private String oldUrgency;

    /** 原紧急程度名称 */
    private String oldUrgencyName;

    /** 新紧急程度编码 */
    private String newUrgency;

    /** 新紧急程度名称 */
    private String newUrgencyName;

    /** 变更用户ID */
    private String changeUserId;

    /** 变更用户昵称 */
    private String changeUserName;

    /** 变更原因 */
    private String changeReason;

    /** 变更时间 */
    private LocalDateTime changeTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户ID */
    private Long tenantId;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}