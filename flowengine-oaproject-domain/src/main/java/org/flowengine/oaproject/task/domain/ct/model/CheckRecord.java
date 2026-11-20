package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * ct_check_record 领域实体（ct 重构 T0-03，持久化细节留在基础设施层）
 */
@Data
public class CheckRecord {

    private Long id;
    private Long checkItemId;
    private Long taskId;
    private LocalDate checkDate;
    private String result;
    private Integer finished;
    private Long checkBy;
    private LocalDateTime createTime;
    private String tenantId;
}
