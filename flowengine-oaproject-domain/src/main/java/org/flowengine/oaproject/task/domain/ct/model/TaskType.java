package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * ct_type 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class TaskType {

    private Long id;
    private String code;
    private String name;
    private String icon;
    private Integer builtin;
    private Long fieldSchemeId;
    private Long statusSchemeId;
    private Integer enabled;
    private Integer sortOrder;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String tenantId;
}
