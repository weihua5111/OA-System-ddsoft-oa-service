package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ct_worklog 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class Worklog {

    private Long id;
    private Long taskId;
    private Long userId;
    private LocalDate workDate;
    private BigDecimal hours;
    private BigDecimal remainingHours;
    private String content;
    private Integer status;
    private Long auditUserId;
    private String auditComment;
    private LocalDateTime auditTime;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String tenantId;
}
