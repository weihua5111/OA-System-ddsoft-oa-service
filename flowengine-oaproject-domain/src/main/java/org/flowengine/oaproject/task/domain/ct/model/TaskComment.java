package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * ct_comment 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class TaskComment {

    private Long id;
    private Long taskId;
    private Long parentId;
    private String scope;
    private String content;
    private Integer likeCount;
    private Long userId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String tenantId;
}
