package org.flowengine.audit.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.stat.CoverageGroup;
import org.flowengine.audit.domain.model.stat.CountGroup;
import org.flowengine.audit.domain.model.stat.HeatmapCell;
import org.flowengine.audit.domain.model.stat.TrendPoint;
import org.flowengine.audit.domain.model.stat.UncoveredRisk;
import org.flowengine.audit.domain.repository.ControlDashboardRepository;
import org.flowengine.audit.infrastructure.mapper.AuditDashboardStatMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 内控看板读模型仓储实现：聚合 SQL 集中在 {@link AuditDashboardStatMapper}，标量结果空值兜底为 0。
 */
@Repository("auditControlDashboardRepositoryImpl")
@RequiredArgsConstructor
public class ControlDashboardRepositoryImpl implements ControlDashboardRepository {

    private final AuditDashboardStatMapper statMapper;

    private static long zero(Long value) {
        return value == null ? 0L : value;
    }

    @Override
    public long countRisks() {
        return zero(statMapper.countRisks());
    }

    @Override
    public long countAssessedRisks() {
        return zero(statMapper.countAssessedRisks());
    }

    @Override
    public long countRisksByLevel(String level) {
        return zero(statMapper.countRisksByLevel(level));
    }

    @Override
    public long countAssessRecords() {
        return zero(statMapper.countAssessRecords());
    }

    @Override
    public long countControls() {
        return zero(statMapper.countControls());
    }

    @Override
    public long countKeyControls() {
        return zero(statMapper.countKeyControls());
    }

    @Override
    public long countTestedControls() {
        return zero(statMapper.countTestedControls());
    }

    @Override
    public long countEffectiveControls() {
        return zero(statMapper.countEffectiveControls());
    }

    @Override
    public long countRcm() {
        return zero(statMapper.countRcm());
    }

    @Override
    public long countRcmByStatus(String status) {
        return zero(statMapper.countRcmByStatus(status));
    }

    @Override
    public Integer latestPublishedRcmVersion() {
        return statMapper.latestPublishedRcmVersion();
    }

    @Override
    public long countDeficiencies() {
        return zero(statMapper.countDeficiencies());
    }

    @Override
    public long countDeficienciesByLevel(String level) {
        return zero(statMapper.countDeficienciesByLevel(level));
    }

    @Override
    public long countDeficienciesByStatus(String status) {
        return zero(statMapper.countDeficienciesByStatus(status));
    }

    @Override
    public long countOverdueDeficiencies() {
        return zero(statMapper.countOverdueDeficiencies());
    }

    @Override
    public List<CountGroup> deficiencyGroupByLevel() {
        return statMapper.deficiencyGroupByLevel();
    }

    @Override
    public List<CountGroup> deficiencyGroupBySource() {
        return statMapper.deficiencyGroupBySource();
    }

    @Override
    public List<CountGroup> deficiencyGroupByOrg() {
        return statMapper.deficiencyGroupByOrg();
    }

    @Override
    public List<CountGroup> deficiencyGroupByStatus() {
        return statMapper.deficiencyGroupByStatus();
    }

    @Override
    public long countCsaSchemes() {
        return zero(statMapper.countCsaSchemes());
    }

    @Override
    public long countCsaTasks() {
        return zero(statMapper.countCsaTasks());
    }

    @Override
    public long countCsaTasksDone() {
        return zero(statMapper.countCsaTasksDone());
    }

    @Override
    public long countSodConflictsByStatus(String status) {
        return zero(statMapper.countSodConflictsByStatus(status));
    }

    @Override
    public long countCertCompliantControls() {
        return zero(statMapper.countCertCompliantControls());
    }

    @Override
    public long countCertControlEntries() {
        return zero(statMapper.countCertControlEntries());
    }

    @Override
    public long countExternalFindings() {
        return zero(statMapper.countExternalFindings());
    }

    @Override
    public long countExternalOpenFindings() {
        return zero(statMapper.countExternalOpenFindings());
    }

    @Override
    public List<HeatmapCell> heatmap(String type) {
        if ("residual".equalsIgnoreCase(type)) {
            return statMapper.heatmapResidual();
        }
        return statMapper.heatmapInherent();
    }

    @Override
    public List<CoverageGroup> coverageByDimension() {
        return statMapper.coverageByDimension();
    }

    @Override
    public List<UncoveredRisk> listUncoveredRisks(int limit) {
        int safe = Math.max(1, Math.min(limit, 200));
        return statMapper.listUncoveredRisks(safe);
    }

    @Override
    public List<TrendPoint> trendAssessments() {
        return statMapper.trendAssessments();
    }

    @Override
    public List<TrendPoint> trendControlTests() {
        return statMapper.trendControlTests();
    }

    @Override
    public List<TrendPoint> trendDeficiencyNew() {
        return statMapper.trendDeficiencyNew();
    }

    @Override
    public List<TrendPoint> trendDeficiencyClosed() {
        return statMapper.trendDeficiencyClosed();
    }

    @Override
    public List<TrendPoint> trendCsaDone() {
        return statMapper.trendCsaDone();
    }
}
