package org.flowengine.audit.domain.model.query;

import lombok.Data;

/** SoD 冲突记录分页查询条件。 */
@Data
public class SodConflictQuery {

    private String keyword;

    private String status;

    private String riskLevel;

    private String ruleId;

    private int pageNum = 1;

    private int pageSize = 20;
}
