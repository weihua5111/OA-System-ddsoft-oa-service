package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 业务领域树节点（领域 › 一级业务 › 二级业务 › 业务事项，最多 4 级）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class StdBizDomain extends AuditEntity {

    private String code;

    private String name;

    private String parentId;

    private String path;

    private Integer level;

    private Integer sort;

    private String domainOwnerId;

    private String domainOwnerName;

    /** ENABLE / DISABLE */
    private String status;

    private String remark;
}
