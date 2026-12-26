package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 授权矩阵主实体：版本 / 生效日 / 审批层级。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AuthorityMatrix extends AuditEntity {

    private String orgName;

    private String code;

    private String name;

    private Integer versionNo;

    private LocalDate effectiveDate;

    private String approvalLevel;

    /** DRAFT 草稿 / ACTIVE 在用 / ARCHIVED 归档 */
    private String status;

    private String ownerId;

    private String ownerName;

    private String remark;
}
