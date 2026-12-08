package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskRead;

/**
 * 任务按人阅读回执持久化实体（collab_task_read，P1-06）
 *
 * <p>替代 collab_task.read_flag 的任务级全局标志：分配/抄送时生成应读名单，
 * 每人独立已读状态，支撑「未读 24h 二次提醒」与管理者批量查看。
 *
 */
@Data
@TableName("collab_task_read")
public class CollabTaskReadPO implements CollabTaskRead, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private Long userId;

    /** 0未读/1已读 */
    private Integer readFlag;

    private LocalDateTime readTime;

    private LocalDateTime createTime;

    private Integer delFlag;

    private String tenantId;
}