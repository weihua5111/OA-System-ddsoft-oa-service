package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 外部认证（ISO27001/37301/37001 等）主实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Certification extends AuditEntity {

    private String orgName;

    private String certCode;

    private String certName;

    private String standard;

    private String certNo;

    private String certBody;

    private String scopeText;

    private LocalDate validFrom;

    private LocalDate validTo;

    private LocalDate issueDate;

    /** PLANNED / ACTIVE / EXPIRED / REVOKED / FAIL */
    private String status;

    private String remark;
}
