package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskBaseline;

/**
 * 多版本基线持久化实体（collab_task_baseline，B-P2-05）
 *
 * <p>snapshot 保存某一时刻的任务快照 JSON，支持同一项目内保存/切换/对比多版基线。
 *
 */
@Data
@TableName("collab_task_baseline")
public class CollabTaskBaselinePO implements CollabTaskBaseline, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 基线名称（版本名） */
    private String name;

    /** 关联项目（可空=全局范围） */
    private Long projectId;

    /** 任务快照 JSON */
    private String snapshot;

    /** 基线版本号 */
    private Integer version;

    /** 是否当前生效基线 1是/0否 */
    private Integer isCurrent;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;
}