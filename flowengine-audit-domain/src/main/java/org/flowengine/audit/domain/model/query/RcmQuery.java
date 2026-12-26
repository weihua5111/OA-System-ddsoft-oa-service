package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * RCM 列表查询条件。
 */
@Data
public class RcmQuery {

    private String keyword;

    private Integer rcmYear;

    private String status;

    private int pageNum = 1;

    private int pageSize = 20;
}