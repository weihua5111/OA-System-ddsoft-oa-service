package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * SoD 扫描日志：每次自动/手动扫描的范围、冲突数与状态。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SodScanLog extends AuditEntity {

    /** MANUAL 手动 / SCHEDULED 定时 */
    private String scanType;

    private Integer totalGrants;

    private Integer scannedRoles;

    private Integer conflictCount;

    private Integer newConflictCount;

    /** SUCCESS 成功 / FAILED 失败 */
    private String status;

    private String operator;

    private String remark;

    private String snapshotJson;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;
}
