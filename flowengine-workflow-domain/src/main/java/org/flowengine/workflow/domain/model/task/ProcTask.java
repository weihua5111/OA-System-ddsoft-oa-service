package org.flowengine.workflow.domain.model.task;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程任务领域模型（ProcTask 列集，对应 fe_wf_task 表）。
 *
 * <p>AD-002 第十批（ProcessTaskApplicationService 注入端口化）新增：
 * 按 {@code ProcTaskPO} 字段集（含顺序与拼写）逐字平移，PO 不再出 infrastructure。
 *
 * <p><b>为什么需要全 27 字段</b>：签收/完成是整行读改写
 * （selectByTaskId 读回 → 改 assignee/status/endTime → updateById 按非 null 列写回），
 * 漏一列即改变写回口径。processInstanceId/definitionKey 两列在 selectByTaskId
 * 投影中不出现（读侧恒 null、写侧不落列），与迁移前 PO 直读口径一致。
 *
 * <p>PO 上的 MyBatis-Plus 注解不带入领域。
 */
@Data
public class ProcTask {

    /** 主键（MP ASSIGN_ID 生成） */
    private Long id;

    /** 任务ID（fe_wf_task.task_id，NOT NULL） */
    private String taskId;

    /** 任务名称 */
    private String taskName;

    /** 任务定义Key（fe_wf_task.task_def_key，可空） */
    private String taskDefKey;

    /** 流程实例 ID（fe_wf_task.process_instance_id，NOT NULL；selectByTaskId 投影不含此列） */
    private String processInstanceId;

    /** 流程定义 Key（fe_wf_task.definition_key，NOT NULL；selectByTaskId 投影不含此列） */
    private String definitionKey;

    /** 流程实例 ID（fe_wf_task.proc_inst_id，可空，兼容旧映射） */
    private String procInstId;

    /** 流程定义ID（fe_wf_task.proc_def_id，可空） */
    private String procDefId;

    /** 流程定义Key（fe_wf_task.proc_def_key，可空） */
    private String procDefKey;

    /** 任务状态: 0-未签收, 1-已签收, 2-已完成, 3-已驳回 */
    private Integer status;

    /** 任务类型: normal-普通, counterSign-会签, parallelSign-并行签 */
    private String taskType;

    /** 任务节点类型 */
    private String nodeType;

    /** 办理人用户ID */
    private String assignee;

    /** 候选用户ID列表(JSON) */
    private String candidateUsers;

    /** 候选角色ID列表(JSON) */
    private String candidateGroups;

    /** 任务创建时间 */
    private LocalDateTime createTime;

    /** 任务完成时间 */
    private LocalDateTime endTime;

    /** 任务到期时间 */
    private LocalDateTime dueDate;

    /** 优先级别 */
    private String priority;

    /** 业务Key */
    private String businessKey;

    /** 业务类型 */
    private String businessType;

    /** 租户ID */
    private Long tenantId;

    /** 创建人 */
    private String createBy;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 备注 */
    private String remark;
}