package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskSegment;

/**
 * 任务拆分段持久化实体（collab_task_segment，B-P2-06 甘特拆条）
 *
 */
@Data
@TableName("collab_task_segment")
public class CollabTaskSegmentPO implements CollabTaskSegment, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联任务ID */
    private Long taskId;

    /** 分段名称 */
    private String name;

    /** 分段开始时间 */
    private LocalDateTime startTime;

    /** 分段结束时间 */
    private LocalDateTime endTime;

    /** 分段进度 0-100 */
    private Integer progress;

    /** 排序号 */
    private Integer sortOrder;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 软删标记 0存在/1删除 */
    private Integer delFlag;
}