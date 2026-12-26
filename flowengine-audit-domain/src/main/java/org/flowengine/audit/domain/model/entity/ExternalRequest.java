package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * PBC 式资料需求：需求 → 上传 → 签收 → 确认。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ExternalRequest extends AuditEntity {

    private String requestCode;

    private String title;

    private String category;

    private String period;

    private LocalDate deadline;

    /** UPLOADING / UPLOADED / RECEIVED / CONFIRMED */
    private String status;

    private String requester;

    private String provider;

    private LocalDateTime uploadedAt;

    private LocalDateTime receivedAt;

    private LocalDateTime confirmedAt;

    private Integer isOverdue;

    private String remark;
}
