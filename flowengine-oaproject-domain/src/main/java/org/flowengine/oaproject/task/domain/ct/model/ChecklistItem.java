package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * ct_checklist 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class ChecklistItem {

    private Long id;
    private Long taskId;
    private Long subTaskId;
    private String title;
    private Integer checked;
    private Long assigneeId;
    private LocalDate dueDate;
    private String checkCycle;
    private LocalDate nextCheckDate;
    private Integer sortOrder;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String tenantId;
}
