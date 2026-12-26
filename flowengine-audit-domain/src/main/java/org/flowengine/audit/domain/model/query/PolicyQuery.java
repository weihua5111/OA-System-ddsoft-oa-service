package org.flowengine.audit.domain.model.query;

import lombok.Data;

/** 制度库分页查询条件。 */
@Data
public class PolicyQuery {

    private String keyword;

    private String category;

    private String status;

    private String ownerName;

    private int pageNum = 1;

    private int pageSize = 20;
}
