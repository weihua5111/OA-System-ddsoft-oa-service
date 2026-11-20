package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * ct_baseline_item 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_baseline_item")
public class CtBaselineItemPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 基线ID */
    private Long baselineId;

    /** 任务ID */
    private Long taskId;

    /** 计划开始 */
    private LocalDateTime planStart;

    /** 计划结束 */
    private LocalDateTime planEnd;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户ID */
    private String tenantId;
}
