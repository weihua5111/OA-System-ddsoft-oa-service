package org.flowengine.audit.application.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 风险地图节点纳入风险库结果（幂等：已回填 risk_id 时复用既有风险）。
 */
@Data
@AllArgsConstructor
public class StdRiskSyncResult {

    private String nodeId;

    private String riskId;

    private String riskCode;

    /** true=本次新建风险；false=复用既有风险 */
    private boolean created;
}
