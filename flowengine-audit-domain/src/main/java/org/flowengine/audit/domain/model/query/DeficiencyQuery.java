package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * 缺陷台账分页查询条件。
 */
@Data
public class DeficiencyQuery {

    private String keyword;

    private String level;

    private String source;

    private String status;

    private String orgId;

    private String ownerName;

    /** 1 仅看超期，0 不筛选 */
    private Integer overdue;

    private int pageNum = 1;

    private int pageSize = 20;
}
