package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.stat.CoverageGroup;
import org.flowengine.audit.domain.model.stat.CountGroup;
import org.flowengine.audit.domain.model.stat.HeatmapCell;
import org.flowengine.audit.domain.model.stat.TrendPoint;
import org.flowengine.audit.domain.model.stat.UncoveredRisk;

import java.util.List;

/**
 * 内控看板读模型仓储端口（只读聚合）。
 *
 * <p>口径：所有统计均过滤 `is_deleted = 0`；风险排除 `CANCELLED`，控制排除 `INVALID`。
 * 聚合走数据库侧 GROUP BY / COUNT，不在应用层拉全量明细。
 */
public interface ControlDashboardRepository {

    // ---------- 风险 ----------

    /** 有效风险总数（排除 CANCELLED） */
    long countRisks();

    /** 已评估风险数（状态 ASSESSED / ACTIVE / CLOSED，排除 DRAFT、CANCELLED） */
    long countAssessedRisks();

    /** 按风险等级计数 */
    long countRisksByLevel(String level);

    /** 风险评估记录次数（audit_risk_assess） */
    long countAssessRecords();

    // ---------- 控制 ----------

    /** 有效控制总数（排除 INVALID） */
    long countControls();

    /** 关键控制数（is_key=1，排除 INVALID） */
    long countKeyControls();

    /** 已测试控制数（运行有效性结论 <> NONE，排除 INVALID） */
    long countTestedControls();

    /** 运行有效控制数（operating_effectiveness = EFFECTIVE，排除 INVALID） */
    long countEffectiveControls();

    // ---------- RCM ----------

    long countRcm();

    long countRcmByStatus(String status);

    /** 最新已发布 RCM 的版本号；无已发布时返回 null */
    Integer latestPublishedRcmVersion();

    // ---------- 缺陷 ----------

    long countDeficiencies();

    long countDeficienciesByLevel(String level);

    long countDeficienciesByStatus(String status);

    /** 超期缺陷数（is_overdue = 1） */
    long countOverdueDeficiencies();

    List<CountGroup> deficiencyGroupByLevel();

    List<CountGroup> deficiencyGroupBySource();

    List<CountGroup> deficiencyGroupByOrg();

    List<CountGroup> deficiencyGroupByStatus();

    // ---------- CSA ----------

    long countCsaSchemes();

    long countCsaTasks();

    /** 已提交（完成）CSA 任务数（submitted_at 非空） */
    long countCsaTasksDone();

    // ---------- SoD ----------

    long countSodConflictsByStatus(String status);

    // ---------- 认证 ----------

    /** 认证-控制映射中符合性为 COMPLIANT（符合）的去重控制数 */
    long countCertCompliantControls();

    /** 认证-控制映射记录总数（参考口径） */
    long countCertControlEntries();

    // ---------- 外审发现 ----------

    long countExternalFindings();

    /** 未整改外审发现数（OPEN / RECTIFYING） */
    long countExternalOpenFindings();

    // ---------- 热力图 ----------

    /**
     * 风险 5×5 热力图聚合。
     *
     * @param type `inherent` 固有风险（inherent_likelihood × inherent_impact）；
     *             `residual` 剩余风险（residual_likelihood × residual_impact）
     */
    List<HeatmapCell> heatmap(String type);

    // ---------- 覆盖率 ----------

    /** 按风险维度分组的覆盖率聚合 */
    List<CoverageGroup> coverageByDimension();

    /** 无控制覆盖的风险清单（limit 封顶） */
    List<UncoveredRisk> listUncoveredRisks(int limit);

    // ---------- 趋势 ----------

    List<TrendPoint> trendAssessments();

    List<TrendPoint> trendControlTests();

    List<TrendPoint> trendDeficiencyNew();

    List<TrendPoint> trendDeficiencyClosed();

    List<TrendPoint> trendCsaDone();
}
