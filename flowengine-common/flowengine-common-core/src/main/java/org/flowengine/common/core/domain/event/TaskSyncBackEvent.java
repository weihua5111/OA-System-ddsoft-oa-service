package org.flowengine.common.core.domain.event;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务回写事件（20261206-chenweihua：项目任务、CRM 任务均已与总表同一行）。
 *
 * <p>任务管理中心（collab_task，/collab-task/workbench）编辑/删除任务时发布本事件：
 * <ul>
 *   <li>CRM：同一行上的正文/负责人/计划时间/关联业务由任务中心直接写总表列，
 *       监听方只把「表示法不同」的列翻译回 CRM 扩展列（crm_status / crm_priority / crm_participants）；</li>
 *   <li>项目任务：PM 监听后只补齐 pm_ 扩展列，不反向覆盖总表列，
 *       因此不会形成 A→B→A 循环。</li>
 * </ul>
 * 20261206-chenweihua：CRM 任务不再生成副本，正向同步事件（TaskSyncEvent）已删除，
 * 本事件只承担「回写翻译」，不承担「创建副本」。
 */
@Data
@Builder
public class TaskSyncBackEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** UPSERT（新增或更新）/ DELETE（删除） */
    private String action;

    /** 目标原系统：CRM / PM */
    private String source;

    /** 原系统任务主键（与总表同一行，等于 collab_task.id） */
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
