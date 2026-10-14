package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程实例抄送领域模型（对应 fe_wf_inst_cc 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：InstCcApplicationService /
 * WorkflowBadgeApplicationService 从直连 infrastructure InstCCMapper/InstCCPO
 * 改为走 {@code InstCcRepository} 端口后，PO 不再出 infrastructure。
 * 字段与 {@code InstCCPO} 逐字同名同序（含关联查询的非映射字段 procName/title/... ），
 * 因为 {@code getByUserId}/{@code getByInstId} 的返回值会被 Controller 直接序列化给前端，
 * 改名即破坏 JSON 契约。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstCc {

    /** 主键 */
    private Long id;

    /** 实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 步骤名称 */
    private String stepName;

    /** 任务ID */
    private String taskId;

    /** 抄送人ID */
    private String ccFormUserId;

    /** 被抄送人ID */
    private String ccToUserId;

    /** 被抄送人ID（兼容oa-jees系统） */
    private String ccUserId;

    /** 操作人（兼容） */
    private String operator;

    /** 抄送意见 */
    private String opinion;

    /** 抄送时间 */
    private LocalDateTime ccTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 是否已读: 0-未读, 1-已读 */
    private Integer readStatus;

    /** 读取时间 */
    private LocalDateTime readTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    // ========== 关联查询字段（不映射数据库列）==========

    /** 流程名称 */
    private String procName;

    /** 标题 */
    private String title;

    /** 发起人ID */
    private String starterId;

    /** 发起人名称 */
    private String starterName;

    /** 紧急程度 */
    private String urgency;

    /** 流程定义ID */
    private String procId;
}
