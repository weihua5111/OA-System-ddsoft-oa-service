package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * 外审发现分页查询条件。
 */
@Data
public class ExternalFindingQuery {

    private String keyword;

    private String status;

    private String sourceType;

    private String toIssueStatus;

    private String orgId;

    private int pageNum = 1;

    private int pageSize = 20;
}
