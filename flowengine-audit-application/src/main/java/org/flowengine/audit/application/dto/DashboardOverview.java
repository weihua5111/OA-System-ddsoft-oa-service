package org.flowengine.audit.application.dto;

import lombok.Data;
import org.flowengine.audit.domain.model.entity.AuditOperationLog;
import org.flowengine.audit.domain.model.entity.Risk;
import org.flowengine.audit.domain.model.stat.HeatmapCell;

import java.util.List;

/**
 * 内控驾驶舱总览（一次请求返回首屏全部 KPI 与分布，减少往返）。
 */
@Data
public class DashboardOverview {

    /* ---------- 风险 ---------- */
    private long riskTotal;

    private long keyRiskTotal;

    private long criticalRiskCount;

    private long highRiskCount;

    private long activeRiskCount;

    private long draftRiskCount;

    private long assessCount;

    private List<NameValue> riskLevelDist;

    private List<NameValue> dimensionDist;

    private List<NameValue> riskStatusDist;

    private List<HeatmapCell> heatmap;

    private List<Risk> topRisks;

    /* ---------- 控制 ---------- */
    private long controlTotal;

    private long keyControlTotal;

    private long controlTested;

    private long controlEffective;

    private double controlTestRate;

    private double controlEffectiveRate;

    private List<NameValue> controlModeDist;

    private List<NameValue> controlEffectivenessDist;

    /* ---------- RCM ---------- */
    private long rcmTotal;

    private long publishedRcmCount;

    private String latestRcmId;

    private String latestRcmName;

    private String latestRcmStatus;

    private Integer latestRcmYear;

    private Integer latestRcmVersion;

    private double coverageRate;

    private double keyCoverageRate;

    private List<NameValue> rcmStatusDist;

    /* ---------- 动态 ---------- */
    private List<AuditOperationLog> recentLogs;
}