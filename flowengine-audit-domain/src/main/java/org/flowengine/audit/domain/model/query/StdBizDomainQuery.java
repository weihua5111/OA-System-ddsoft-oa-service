package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * 业务领域树查询条件（树检索，不分页）。
 */
@Data
public class StdBizDomainQuery {

    private String parentId;

    private Integer level;

    private String keyword;

    private String status;
}
