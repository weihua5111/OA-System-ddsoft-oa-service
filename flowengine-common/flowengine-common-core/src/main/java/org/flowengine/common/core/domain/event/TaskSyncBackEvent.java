package org.flowengine.common.core.domain.event;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务反向同步事件（20261130-chenweihua）。
 *
 * <p>任务管理中心（collab_task，/collab-task/workbench）编辑/删除同步副本时发布本事件，
 * CRM / 项目模块监听后把变更写回各自的原系统表（fe_crm_task / pm_task）。
 * 与 {@link TaskSyncEvent} 配合形成双向同步：
 * <pre>
 *   CRM/PM 写原表 → TaskSyncEvent → collab_task 副本
 *   collab_task 副本写总表 → TaskSyncBackEvent → CRM/PM 原表
 * </pre>
 *
 * <p>【防循环】回写原系统时必须设置 {@link TaskSyncContext#setBackSync(boolean)}，
 * 原系统 publishSync 检测到该标记后不再发布正向事件，避免 A→B→A 无限回写。
 *
 * @see TaskSyncContext
 */
@Data
@Builder
public class TaskSyncBackEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** UPSERT（新增或更新）/ DELETE（删除） */
    private String action;

    /** 目标原系统：CRM / PM */
    private String source;

    /** 原系统任务主键（fe_crm_task.id / pm_task.id） */
    private Long sourceId;

    private String title;

    private String description;

    /** 总表 type；CRM/PM 类型体系不同，回写时仅能识别才覆盖 */
    private String taskType;

    /** 总表数字状态（OaTaskStatus），由监听方映射为原系统状态 key */
    private Integer status;

    /** 总表优先级（1低/2中/3高/4紧急），由监听方映射为原系统优先级 */
    private Integer priority;

    /** 负责人 ID（CRM ownerId / PM assigneeId） */
    private Long ownerId;

    /** 进度 0-100，仅 PM 有对应字段 */
    private Integer progress;

    private LocalDateTime startTime;

    private LocalDateTime deadline;

    private LocalDateTime finishTime;

    private String participantIds;

    /** 关联业务（工作台可修改业务归属） */
    private String bizType;

    private Long bizId;

    private String bizName;

    /** 操作人，便于原系统审计留痕 */
    private Long operatorId;

    private String operatorName;
}
