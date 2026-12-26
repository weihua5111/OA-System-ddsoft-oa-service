package org.flowengine.audit.domain.rule;

/**
 * R-HB-004：风险地图节点「纳入风险库」幂等守卫。
 * 节点已回填 risk_id 时直接复用既有风险，重复调用不得生成重复风险。
 */
public final class RiskSyncRule {

    private RiskSyncRule() {
    }

    public static boolean alreadySynced(String riskId) {
        return riskId != null && !riskId.trim().isEmpty();
    }
}
