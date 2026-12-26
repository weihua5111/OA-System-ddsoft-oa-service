package org.flowengine.audit.domain.model.query;

import lombok.Data;

/** 授权矩阵分页查询条件。 */
@Data
public class AuthorityQuery {

    private String keyword;

    private String status;

    private int pageNum = 1;

    private int pageSize = 20;
}
