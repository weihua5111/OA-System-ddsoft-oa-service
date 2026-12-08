package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskMetricDaily;

/**
 * 任务度量每日快照（P2-10）
 *
 */
@Data
@TableName("collab_task_metric_daily")
public class CollabTaskMetricDailyPO implements CollabTaskMetricDaily, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private LocalDate statDate;

    private Long projectId;

    private Integer total;

    private Integer done;

    private Integer inProgress;

    private Integer overdue;

    private Integer created;

    private java.math.BigDecimal remainingHours;
    private LocalDateTime createTime;

    private String tenantId;
}
