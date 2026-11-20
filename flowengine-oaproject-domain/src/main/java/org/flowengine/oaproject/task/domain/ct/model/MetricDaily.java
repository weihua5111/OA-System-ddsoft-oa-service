package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ct_metric_daily 领域实体（ct 重构 T0-07）
 */
@Data
public class MetricDaily {

    private Long id;
    private LocalDate statDate;
    private Long setId;
    private Integer total;
    private Integer done;
    private Integer inProgress;
    private Integer overdue;
    private Integer created;
    private BigDecimal remainingHours;
    private LocalDateTime createTime;
    private String tenantId;
}
