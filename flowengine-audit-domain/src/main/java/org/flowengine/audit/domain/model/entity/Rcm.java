package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险控制矩阵（RCM）主实体，按 年度 × 组织 维护一份。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Rcm extends AuditEntity {

    private String orgName;

    private Integer rcmYear;

    private String name;

    private String status;

    /** 已发布版本号；0 表示尚未发布 */
    private Integer versionNo;

    private Integer itemCount;

    private Integer riskCount;

    private LocalDateTime publishedAt;

    private String publishedBy;

    private String remark;
}