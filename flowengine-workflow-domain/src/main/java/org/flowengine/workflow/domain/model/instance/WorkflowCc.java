package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程抄送领域模型（对应 fe_wf_cc 表）
 * <p>
 * 字段与 {@code WorkflowCcPO} 逐字同名：前端按驼峰键取值，改名即破坏 API 契约。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowCc {

    /** 主键 */
    private Long id;

    /** 抄送ID */
    private String ccId;

    /** 流程实例ID */
    private String instId;

    /** 步骤实例ID */
    private String stepInstId;

    /** 任务ID */
    private String taskId;

    /** 流程定义ID */
    private String procId;

    /** 流程名称 */
    private String procName;

    /** 步骤名称 */
    private String stepName;

    /** 发起人ID */
    private String starterId;

    /** 发起人名称 */
    private String starterName;

    /** 发起时间 */
    private LocalDateTime startTime;

    /** 标题 */
    private String title;

    /** 紧急程度 */
    private String urgency;

    /** 抄送人ID */
    private String ccUserId;

    /** 抄送人名称 */
    private String ccUserName;

    /** 抄送时间 */
    private LocalDateTime ccTime;

    /** 阅读状态: 0-未读, 1-已读 */
    private Integer readStatus;

    /** 阅读时间 */
    private LocalDateTime readTime;

    /** 租户ID */
    private Long tenantId;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
