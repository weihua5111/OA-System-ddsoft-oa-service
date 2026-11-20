package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * ct_activity 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class TaskActivity {

    private Long id;
    private Long taskId;
    private String actionType;
    private String fieldName;
    private String beforeValue;
    private String afterValue;
    private Long operatorId;
    private LocalDateTime createTime;
    private String tenantId;
}
