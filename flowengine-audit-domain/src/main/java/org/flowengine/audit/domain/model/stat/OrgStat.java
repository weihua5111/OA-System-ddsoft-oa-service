package org.flowengine.audit.domain.model.stat;

import lombok.Data;

import java.math.BigDecimal;

/**
 * CSA 按单位统计单元。
 */
@Data
public class OrgStat {

    private String orgName;

    private Integer totalTasks;

    private Integer submittedTasks;

    private BigDecimal avgScore;

    public OrgStat() {
    }

    public OrgStat(String orgName, Integer totalTasks, Integer submittedTasks, BigDecimal avgScore) {
        this.orgName = orgName;
        this.totalTasks = totalTasks;
        this.submittedTasks = submittedTasks;
        this.avgScore = avgScore;
    }
}
