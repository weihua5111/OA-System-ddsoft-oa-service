package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * ct_recurrence 领域实体（ct 重构 T0-07）
 */
@Data
public class Recurrence {

    private Long id;
    private Long taskId;
    private String freq;
    private Integer intervalNum;
    private Integer dayOfWeek;
    private Integer dayOfMonth;
    private LocalDate startDate;
    private LocalDate endDate;
    private String ruleJson;
    private LocalDate lastGenDate;
    private Integer enabled;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String tenantId;
}
