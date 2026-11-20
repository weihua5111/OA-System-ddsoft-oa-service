package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * ct_relation 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class TaskRelation {

    private Long id;
    private Long sourceTaskId;
    private String relationType;
    private String targetType;
    private Long targetId;
    private String externalNo;
    private Long createBy;
    private LocalDateTime createTime;
    private String tenantId;
}
