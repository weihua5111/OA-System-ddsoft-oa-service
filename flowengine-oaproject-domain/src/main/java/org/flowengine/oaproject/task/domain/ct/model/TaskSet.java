package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ct_set 领域实体（ct 重构 T0-07）
 */
@Data
public class TaskSet {

    private Long id;
    private String name;
    private Long parentId;
    private String stage;
    private BigDecimal capacityHours;
    private String description;
    private Integer sortOrder;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String tenantId;
}
