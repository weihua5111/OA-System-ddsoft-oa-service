package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 缺陷整改措施：措施、责任人、期限、进度、佐证与验证结论。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DeficiencyAction extends AuditEntity {

    private String deficiencyId;

    private String measure;

    private String ownerId;

    private String ownerName;

    private String ownerDept;

    private LocalDate deadline;

    /** PENDING / IN_PROGRESS / DONE / VERIFIED */
    private String status;

    private Integer progress;

    private String evidence;

    private String verifiedBy;

    private LocalDateTime verifiedAt;

    private String verifyConclusion;

    private String verifyNote;

    private Integer sort;
}
