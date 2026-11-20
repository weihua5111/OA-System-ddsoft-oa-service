package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * ct_progress 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class Progress {

    private Long id;
    private Long taskId;
    private Long authorId;
    private String title;
    private String content;
    private String health;
    private Integer progressValue;
    private LocalDate workDate;
    private String reportKind;
    private Integer reviewStatus;
    private Long reviewerId;
    private String reviewComment;
    private LocalDateTime reviewTime;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String tenantId;
}
