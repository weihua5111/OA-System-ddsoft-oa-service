package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * ct_risk 领域实体（ct 重构 T0-07）
 */
@Data
public class Risk {

    private Long id;
    private Long taskId;
    private String riskType;
    private Integer riskLevel;
    private Integer status;
    private Integer overdueDays;
    private LocalDateTime scanTime;
    private Long urgeBy;
    private String urgeComment;
    private LocalDateTime urgeTime;
    private Long solveBy;
    private LocalDateTime solveTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String tenantId;
}
