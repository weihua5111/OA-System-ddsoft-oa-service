package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * 评价报告分页查询条件。
 */
@Data
public class EvaluationQuery {

    private String keyword;

    private Integer evalYear;

    private String status;

    private String conclusion;

    private String orgId;

    private int pageNum = 1;

    private int pageSize = 20;
}
