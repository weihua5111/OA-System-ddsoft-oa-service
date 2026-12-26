package org.flowengine.audit.domain.model.query;

import lombok.Data;

/** 流程库分页查询条件。 */
@Data
public class ProcessQuery {

    private String keyword;

    private String businessLine;

    private String status;

    private String ownerName;

    private int pageNum = 1;

    private int pageSize = 20;
}
