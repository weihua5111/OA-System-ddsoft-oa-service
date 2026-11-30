package org.flowengine.common.core.domain.event;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务同步事件（20261130-chenweihua）。
 *
 * <p>CRM 任务（fe_crm_task）与项目任务（pm_task）在新增/修改/删除时发布本事件，
 * 任务管理中心（collab_task，/collab-task/workbench）监听后把任务写入总表，
 * 使工作台成为所有任务的统一管理入口。三方模块互不依赖，靠本事件解耦。
 *
 * <p>【为什么不是直接调接口】crm-application / pm-application / oaproject-application
 * 三者没有依赖关系，直接调用会引入循环依赖；事件由 spring-context 提供，三方均已具备。
 *
 */
@Data
@Builder
public class TaskSyncEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 事件类型：UPSERT（新增或更新）/ DELETE（删除） */
    private String action;

    /** 来源模块：CRM / PM */
    private String source;

    /** 来源任务的原始 ID（fe_crm_task.id 或 pm_task.id） */
    private Long sourceId;

    /** 业务类型：customer / lead / opportunity / order / contract / project 等 */
    private String bizType;

    /** 业务 ID（CRM 的 biz_id 或 PM 的 project_id） */
    private Long bizId;

    /** 业务名称（客户名 / 项目名等，用于总表展示） */
    private String bizName;

    /** 任务标题 */
    private String title;

    /** 任务描述 */
    private String description;

    /** 任务类型：normal / followup / task / milestone 等 */
    private String taskType;

    /** 来源状态（原系统的状态字符串，如 not_started / doing / finished） */
    private String sourceStatus;

    /** 优先级：高 / 中 / 低 / 重要且紧急 等（由监听方映射为 collab_task 的 1-4） */
    private String priority;

    /** 负责人 ID */
    private Long ownerId;

    /** 创建人 ID */
    private Long creatorId;

    /** 部门 ID */
    private Long deptId;

    /** 计划开始时间 */
    private LocalDateTime startTime;

    /** 截止时间 */
    private LocalDateTime deadline;

    /** 完成时间 */
    private LocalDateTime finishTime;

    /** 参与人 ID（逗号分隔） */
    private String participantIds;

    /** 回跳来源任务的地址（不传时由监听方按 source 规则生成） */
    private String sourceUrl;
}
