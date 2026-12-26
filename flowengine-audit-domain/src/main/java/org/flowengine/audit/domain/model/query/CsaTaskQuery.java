package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * CSA 自评任务分页查询条件。
 */
@Data
public class CsaTaskQuery {

    private String schemeId;

    private String status;

    private String respondentId;

    private String respondentOrgName;

    private String keyword;

    private int pageNum = 1;

    private int pageSize = 20;
}
