package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程任务持久化对象 - 对应 fe_wf_task 表
 * <p>
 * 说明：fe_wf_task 表里有冗余列：
 * <ul>
 *   <li>{@code process_instance_id} —— NOT NULL，业务侧统一字段名（按 SQL 设计约定）</li>
 *   <li>{@code proc_inst_id} —— 允许为 NULL，兼容旧版 MyBatis-Plus 字段名映射</li>
 *   <li>{@code definition_key} —— NOT NULL，冗余的流程定义 Key</li>
 * </ul>
 * NOT NULL 列必须在 PO 里有对应字段，否则 MyBatis-Plus 自动 INSERT 时不会写这些列，
 * 进而触发 NOT NULL 约束、污染外层事务，导致流程启动失败。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_task")
public class ProcTaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 任务ID（fe_wf_task.task_id，NOT NULL） */
    private String taskId;

    /** 任务名称 */
    private String taskName;

    /** 任务定义Key（fe_wf_task.task_def_key，可空） */
    private String taskDefKey;

    /**
     * 流程实例 ID（fe_wf_task.process_instance_id，NOT NULL）。
     * <p>
     * 20260723-新增：之前该字段在 PO 里缺失，MyBatis-Plus 自动 INSERT 时不会写它，
     * 而表里又是 NOT NULL，导致 Flowable 启动流程时（{@code FlowableTaskEventListener.handleTaskCreated}）
     * 插入 fe_wf_task 直接抛 {@code null value in column "process_instance_id"} 异常，
     * 进而污染外层事务，连带 fe_wf_inst_info 也回滚（用户点【在线办理】后页面看似报错、数据库也没生成实例）。
     * 这里显式映射到 {@code process_instance_id} 列，保证 INSERT 时能写入。
     * 写入逻辑见 {@code FlowableTaskEventListener.convertToProcTaskPO}。
     */
    @TableField("process_instance_id")
    private String processInstanceId;

    /**
     * 流程定义 Key（fe_wf_task.definition_key，NOT NULL）。
     * <p>
     * 20260723-新增：与 processInstanceId 同一次修复，PO 缺少 definition_key 字段，
     * MyBatis-Plus 自动 INSERT 不会写它，导致 NOT NULL 约束失败。
     * 该字段内容取自 Flowable taskInfo.processDefinitionId（形如 {@code model_xxx:2:yyy}）的冒号前段。
     */
    @TableField("definition_key")
    private String definitionKey;

    /**
     * 流程实例 ID（fe_wf_task.proc_inst_id，可空，兼容旧映射）。
     * <p>
     * 与 {@link #processInstanceId} 内容保持一致：同一份 instId 写两列。
     */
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
