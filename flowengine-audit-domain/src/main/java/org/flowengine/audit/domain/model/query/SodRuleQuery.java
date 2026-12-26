package org.flowengine.audit.domain.model.query;

import lombok.Data;

/** SoD 规则分页查询条件。 */
@Data
public class SodRuleQuery {

    private String keyword;

    private String status;

    private String riskLevel;

    private int pageNum = 1;

    private int pageSize = 20;
}
