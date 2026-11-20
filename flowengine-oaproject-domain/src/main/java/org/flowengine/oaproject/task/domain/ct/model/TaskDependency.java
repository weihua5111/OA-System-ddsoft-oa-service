package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * ct_dependency 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class TaskDependency {

    private Long id;
    private Long taskId;
    private Long targetTaskId;
    private String depType;
    private Integer lagDays;
    private Long createBy;
    private LocalDateTime createTime;
    private String tenantId;
}
