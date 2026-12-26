package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * 手册版本分页查询条件。
 */
@Data
public class StdHandbookQuery {

    private Integer year;

    private Integer versionNo;

    private String status;

    private int pageNum = 1;

    private int pageSize = 20;
}
