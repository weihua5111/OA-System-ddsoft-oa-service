package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * ct_attachment 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class TaskAttachment {

    private Long id;
    private String bizType;
    private Long bizId;
    private Long fileId;
    private String fileName;
    private Long fileSize;
    private String fileType;
    private String permission;
    private Long uploadBy;
    private LocalDateTime createTime;
    private String tenantId;
}
