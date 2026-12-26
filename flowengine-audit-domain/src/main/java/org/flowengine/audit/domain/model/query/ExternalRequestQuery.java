package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * PBC 需求分页查询条件。
 */
@Data
public class ExternalRequestQuery {

    private String keyword;

    private String status;

    private String category;

    private String orgId;

    /** 1 仅看超期，0 不筛选 */
    private Integer overdue;

    private int pageNum = 1;

    private int pageSize = 20;
}
