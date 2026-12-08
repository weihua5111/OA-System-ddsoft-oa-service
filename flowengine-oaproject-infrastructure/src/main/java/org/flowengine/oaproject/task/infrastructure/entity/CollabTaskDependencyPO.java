package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskDependency;

/**
 * 任务依赖持久化实体（collab_task_dependency，前驱/后继 FS/SS/FF/SF）
 *
 */
@Data
@TableName("collab_task_dependency")
public class CollabTaskDependencyPO implements CollabTaskDependency, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 当前任务ID */
    private Long taskId;

    /** 被依赖任务ID（前驱） */
    private Long targetTaskId;

    /** 依赖类型 FS/SS/FF/SF */
    private String depType;

    /** 依赖滞后天数（P1-05） */
    private Integer lagDays;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}