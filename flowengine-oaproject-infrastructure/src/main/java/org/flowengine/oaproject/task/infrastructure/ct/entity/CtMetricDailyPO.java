package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * ct_metric_daily 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_metric_daily")
public class CtMetricDailyPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 统计日期 */
    private LocalDate statDate;

    /** 任务集ID */
    private Long setId;

    /** 总数 */
    private Integer total;

    /** 完成数 */
    private Integer done;

    /** 进行中数 */
    private Integer inProgress;

    /** 逾期数 */
    private Integer overdue;

    /** 新建数 */
    private Integer created;

    /** 剩余工时（TAPD 进度公式） */
    private BigDecimal remainingHours;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户ID */
    private String tenantId;
}
