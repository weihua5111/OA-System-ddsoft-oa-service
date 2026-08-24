package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务操作日志持久化实体（collab_task_log，审计级、不可删）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("collab_task_log")
public class CollabTaskLogPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    /** create/update/status/assign/... */
    private String actionType;

    private String actionDesc;

    private String beforeValue;

    private String afterValue;

    private Long operatorId;

    private String operatorName;

    private LocalDateTime createTime;
}