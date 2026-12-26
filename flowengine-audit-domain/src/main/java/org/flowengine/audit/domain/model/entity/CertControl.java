package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 认证-控制符合性映射：一条认证覆盖的控制及其符合性评价。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CertControl extends AuditEntity {

    private String certId;

    private String controlId;

    private String controlName;

    /** COMPLIANT / PARTIAL / NON_COMPLIANT / NA */
    private String assessment;

    private String remark;

    private Integer sort;
}
