package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_external_request 的持久化对象。 */
@Data
@TableName("audit_external_request")
public class AuditExternalRequestDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String requestCode;
    private String title;
    private String category;
    private String period;
    private LocalDate deadline;
    private String status;
    private String requester;
    private String provider;
    private LocalDateTime uploadedAt;
    private LocalDateTime receivedAt;
    private LocalDateTime confirmedAt;
    private Integer isOverdue;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
