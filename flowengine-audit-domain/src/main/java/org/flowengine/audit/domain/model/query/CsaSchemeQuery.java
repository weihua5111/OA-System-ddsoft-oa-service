package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * CSA 方案分页查询条件。
 */
@Data
public class CsaSchemeQuery {

    private String keyword;

    private String status;

    private Integer assessYear;

    private int pageNum = 1;

    private int pageSize = 20;
}
