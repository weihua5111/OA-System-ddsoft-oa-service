package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * ct_member 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class TaskMember {

    private Long id;
    private Long taskId;
    private Long userId;
    private String role;
    private Long createBy;
    private LocalDateTime createTime;
    private String tenantId;
}
