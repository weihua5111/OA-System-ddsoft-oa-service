package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_sod_scan_log 的持久化对象。 */
@Data
@TableName("audit_sod_scan_log")
public class AuditSodScanLogDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String scanType;
    private Integer totalGrants;
    private Integer scannedRoles;
    private Integer conflictCount;
    private Integer newConflictCount;
    private String status;
    private String operator;
    private String remark;
    private String snapshotJson;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
