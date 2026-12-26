package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 制度文档主实体：版本化制度（条款、版本、生效日、废止日、到期日、状态、owner）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PolicyDoc extends AuditEntity {

    private String orgName;

    private String code;

    private String name;

    /** PURCHASE 采购 / SALES 销售 / TREASURY 资金 / ASSET 资产 / HR 人力 / FINANCE 财务 / IT 信息安全 / COMPLIANCE 合规 / OTHER 其他 */
    private String category;

    private Integer versionNo;

    private String versionLabel;

    /** DRAFT 待生效 / EFFECTIVE 现行 / ABOLISHED 已废止 / EXPIRED 已过期 */
    private String status;

    private LocalDate effectiveDate;

    private LocalDate abolishDate;

    private LocalDate expireDate;

    private String clauses;

    private String ownerId;

    private String ownerName;

    private String remark;
}
