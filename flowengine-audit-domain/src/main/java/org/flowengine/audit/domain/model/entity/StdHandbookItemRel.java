package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 手册条目与制度 / 控制 / 合规义务 / 风险的外部关联（六维追溯扩展）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class StdHandbookItemRel extends AuditEntity {

    private String itemId;

    /** POLICY / CONTROL / COMPLIANCE / RISK */
    private String relType;

    private String relId;

    private String relCode;

    private String relName;
}
