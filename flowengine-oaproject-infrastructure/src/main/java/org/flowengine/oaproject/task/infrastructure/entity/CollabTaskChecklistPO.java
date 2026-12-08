package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskChecklist;

/**
 * 任务事项/检查项持久化实体（collab_task_checklist）
 *
 * <p>：检查事项必须关联直接子任务（subTaskId），并支持周期化检查
 * （checkCycle + nextCheckDate），到期后由定时检查记录 collab_task_check_record 落结果；
 * 原 checked 字段仅作「事项级完成」标记，与每次检查结果分离，避免历史记录被覆盖。
 *
 */
@Data
@TableName("collab_task_checklist")
public class CollabTaskChecklistPO implements CollabTaskChecklist, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private String title;

    /** 0未勾/1已勾 */
    private Integer checked;

    private Integer sortOrder;

    /** 关联的直接子任务 id（collab_task.parent_id = taskId），新建时必填 */
    private Long subTaskId;

    /** 检查周期 ONCE/DAILY/WEEKLY/BIWEEKLY/MONTHLY */
    private String checkCycle;

    /** 下次检查日期，NULL 表示不限（ONCE 且未检查完时为 NULL） */
    private LocalDate nextCheckDate;

    /** 事项本身的截止日期 */
    private LocalDate dueDate;

    /** 检查事项责任人（执行人） */
    private Long assigneeId;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}