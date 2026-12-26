package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * 外审授权分页查询条件。
 */
@Data
public class ExternalAccessQuery {

    private String keyword;

    private String status;

    private String orgId;

    private int pageNum = 1;

    private int pageSize = 20;
}
