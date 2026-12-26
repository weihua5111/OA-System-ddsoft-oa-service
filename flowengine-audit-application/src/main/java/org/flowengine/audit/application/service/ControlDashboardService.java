package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.NameValue;
import org.flowengine.audit.application.dto.dashboard.DashboardCoverageDto;
import org.flowengine.audit.application.dto.dashboard.DashboardDeficiencyDto;
import org.flowengine.audit.application.dto.dashboard.DashboardHeatmapDto;
import org.flowengine.audit.application.dto.dashboard.DashboardOverviewDto;
import org.flowengine.audit.application.dto.dashboard.DashboardTrendDto;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.stat.CoverageGroup;
import org.flowengine.audit.domain.model.stat.CountGroup;
import org.flowengine.audit.domain.model.stat.HeatmapCell;
import org.flowengine.audit.domain.model.stat.TrendPoint;
import org.flowengine.audit.domain.model.stat.UncoveredRisk;
import org.flowengine.audit.domain.repository.ControlDashboardRepository;
import org.flowengine.audit.domain.rule.DashboardMetricRule;
import org.flowengine.audit.domain.model.enums.DeficiencyLevel;
import org.flowengine.audit.domain.model.enums.DeficiencySource;
import org.flowengine.audit.domain.model.enums.DeficiencyStatus;
import org.flowengine.audit.domain.model.enums.RcmStatus;
import org.flowengine.audit.domain.model.enums.RiskLevel;
import org.flowengine.audit.domain.model.enums.SodConflictStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 内控看板读模型服务（BE-W01-12）。
 *
 * <p>聚合全部走仓储侧 SQL 统计；比率/除零/空态由 {@link DashboardMetricRule} 纯计算兜底。
 * 卡片数字与下钻明细同源同口径（口径见契约 w1-control-dashboard.md）。
 * 读模型不做长期落库快照：查询即席计算；`refresh` 端点用于预热并写操作留痕。
 */
@Service
@RequiredArgsConstructor
public class ControlDashboardService {

    private final ControlDashboardRepository repository;

    private final AuditOpLogger opLogger;

    /** 最近一次刷新时刻（内存态，仅留痕与展示用，不作为查询数据源） */
    private final AtomicReference<LocalDateTime> lastRefreshAt = new AtomicReference<>();

    // ---------- 总览卡片 ----------

    public DashboardOverviewDto overview() {
        DashboardOverviewDto vo = new DashboardOverviewDto();

        DashboardOverviewDto.Risk risk = new DashboardOverviewDto.Risk();
        risk.setTotalRisks(repository.countRisks());
        risk.setAssessedRisks(repository.countAssessedRisks());
        risk.setCriticalRisks(repository.countRisksByLevel(RiskLevel.CRITICAL.getCode()));
        risk.setHighRisks(repository.countRisksByLevel(RiskLevel.HIGH.getCode()));
        risk.setAssessRecords(repository.countAssessRecords());
        vo.setRisk(risk);

        DashboardOverviewDto.Control control = new DashboardOverviewDto.Control();
        long totalControls = repository.countControls();
        long keyControls = repository.countKeyControls();
        long tested = repository.countTestedControls();
        long effective = repository.countEffectiveControls();
        control.setTotalControls(totalControls);
        control.setKeyControls(keyControls);
        control.setTestedControls(tested);
        control.setEffectiveControls(effective);
        control.setTestCoverageRate(DashboardMetricRule.percent(tested, totalControls));
        control.setTestPassRate(DashboardMetricRule.percent(effective, tested));
        vo.setControl(control);

        DashboardOverviewDto.Rcm rcm = new DashboardOverviewDto.Rcm();
        rcm.setTotalRcm(repository.countRcm());
        rcm.setPublishedRcm(repository.countRcmByStatus(RcmStatus.PUBLISHED.getCode()));
        rcm.setLatestVersion(repository.latestPublishedRcmVersion());
        vo.setRcm(rcm);

        DashboardOverviewDto.Deficiency deficiency = new DashboardOverviewDto.Deficiency();
        long defTotal = repository.countDeficiencies();
        long major = repository.countDeficienciesByLevel(DeficiencyLevel.MAJOR.getCode());
        long important = repository.countDeficienciesByLevel(DeficiencyLevel.IMPORTANT.getCode());
        long general = repository.countDeficienciesByLevel(DeficiencyLevel.GENERAL.getCode());
        long rectifying = repository.countDeficienciesByStatus(DeficiencyStatus.RECTIFYING.getCode());
        long closed = repository.countDeficienciesByStatus(DeficiencyStatus.CLOSED.getCode());
        deficiency.setTotalDeficiencies(defTotal);
        deficiency.setMajorDeficiencies(major);
        deficiency.setImportantDeficiencies(important);
        deficiency.setGeneralDeficiencies(general);
        deficiency.setRectifyingDeficiencies(rectifying);
        deficiency.setClosedDeficiencies(closed);
        deficiency.setRectifyRate(DashboardMetricRule.percent(closed, defTotal));
        deficiency.setOverdueDeficiencies(repository.countOverdueDeficiencies());
        vo.setDeficiency(deficiency);

        DashboardOverviewDto.Csa csa = new DashboardOverviewDto.Csa();
        long taskTotal = repository.countCsaTasks();
        long taskDone = repository.countCsaTasksDone();
        csa.setSchemeCount(repository.countCsaSchemes());
        csa.setTaskTotal(taskTotal);
        csa.setTaskDone(taskDone);
        csa.setDoneRate(DashboardMetricRule.percent(taskDone, taskTotal));
        vo.setCsa(csa);

        DashboardOverviewDto.Sod sod = new DashboardOverviewDto.Sod();
        long open = repository.countSodConflictsByStatus(SodConflictStatus.OPEN.getCode());
        long waived = repository.countSodConflictsByStatus(SodConflictStatus.WAIVED.getCode());
        long resolved = repository.countSodConflictsByStatus(SodConflictStatus.RESOLVED.getCode());
        sod.setOpenConflicts(open);
        sod.setWaivedConflicts(waived);
        sod.setResolvedConflicts(resolved);
        sod.setTotalConflicts(open + waived + resolved
                + repository.countSodConflictsByStatus("IGNORED"));
        vo.setSod(sod);

        DashboardOverviewDto.Cert cert = new DashboardOverviewDto.Cert();
        long compliant = repository.countCertCompliantControls();
        cert.setCompliantControls(compliant);
        cert.setCertEntries(repository.countCertControlEntries());
        cert.setCertBaseControls(keyControls);
        cert.setCertRate(DashboardMetricRule.percent(compliant, keyControls));
        vo.setCert(cert);

        DashboardOverviewDto.External external = new DashboardOverviewDto.External();
        external.setTotalFindings(repository.countExternalFindings());
        external.setOpenFindings(repository.countExternalOpenFindings());
        vo.setExternal(external);

        return vo;
    }

    // ---------- 热力图 ----------

    public DashboardHeatmapDto heatmap(String type) {
        String normalized = "residual".equalsIgnoreCase(type) ? "residual" : "inherent";
        List<HeatmapCell> cells = DashboardMetricRule.fillHeatmap(repository.heatmap(normalized));
        DashboardHeatmapDto vo = new DashboardHeatmapDto();
        vo.setType(normalized);
        vo.setScale(5);
        vo.setCells(cells);
        return vo;
    }

    // ---------- 覆盖率 ----------

    public DashboardCoverageDto coverage() {
        List<CoverageGroup> groups = repository.coverageByDimension();
        long total = 0;
        long covered = 0;
        for (CoverageGroup group : groups) {
            long t = group.getTotalRisks() == null ? 0L : group.getTotalRisks();
            long c = group.getCoveredRisks() == null ? 0L : group.getCoveredRisks();
            group.setUncoveredRisks(DashboardMetricRule.uncovered(t, c));
            group.setCoverageRate(DashboardMetricRule.coveragePercent(c, t));
            total += t;
            covered += c;
        }
        List<UncoveredRisk> uncovered = repository.listUncoveredRisks(50);

        DashboardCoverageDto vo = new DashboardCoverageDto();
        vo.setTotalRisks(total);
        vo.setCoveredRisks(covered);
        vo.setUncoveredRiskCount(DashboardMetricRule.uncovered(total, covered));
        vo.setCoverageRate(DashboardMetricRule.coveragePercent(covered, total));
        vo.setGroups(groups);
        vo.setUncoveredRiskList(uncovered == null ? List.of() : uncovered);
        return vo;
    }

    // ---------- 缺陷分布 ----------

    public DashboardDeficiencyDto deficiency() {
        long total = repository.countDeficiencies();
        long closed = repository.countDeficienciesByStatus(DeficiencyStatus.CLOSED.getCode());

        DashboardDeficiencyDto vo = new DashboardDeficiencyDto();
        vo.setTotal(total);
        vo.setMajor(repository.countDeficienciesByLevel(DeficiencyLevel.MAJOR.getCode()));
        vo.setImportant(repository.countDeficienciesByLevel(DeficiencyLevel.IMPORTANT.getCode()));
        vo.setGeneral(repository.countDeficienciesByLevel(DeficiencyLevel.GENERAL.getCode()));
        vo.setClosed(closed);
        vo.setRectifyRate(DashboardMetricRule.percent(closed, total));
        vo.setOverdue(repository.countOverdueDeficiencies());

        vo.setByLevel(toNameValue(repository.deficiencyGroupByLevel(),
                code -> DeficiencyLevel.fromCode(code) == null ? code : DeficiencyLevel.fromCode(code).getLabel()));
        vo.setBySource(toNameValue(repository.deficiencyGroupBySource(),
                code -> DeficiencySource.fromCode(code) == null ? code : DeficiencySource.fromCode(code).getLabel()));
        vo.setByOrg(toNameValue(repository.deficiencyGroupByOrg(), code -> code));
        vo.setByStatus(toNameValue(repository.deficiencyGroupByStatus(),
                code -> DeficiencyStatus.fromCode(code) == null ? code : DeficiencyStatus.fromCode(code).getLabel()));
        return vo;
    }

    // ---------- 趋势 ----------

    public DashboardTrendDto trend(int months) {
        int window = months <= 0 ? 12 : Math.min(months, 36);
        Map<String, TrendPoint> byPeriod = new LinkedHashMap<>();

        merge(byPeriod, repository.trendAssessments(), TrendPoint::getRiskAssess,
                (p, v) -> p.setRiskAssess(v));
        merge(byPeriod, repository.trendControlTests(), TrendPoint::getControlTest,
                (p, v) -> p.setControlTest(v));
        merge(byPeriod, repository.trendDeficiencyNew(), TrendPoint::getDeficiencyNew,
                (p, v) -> p.setDeficiencyNew(v));
        merge(byPeriod, repository.trendDeficiencyClosed(), TrendPoint::getDeficiencyClosed,
                (p, v) -> p.setDeficiencyClosed(v));
        merge(byPeriod, repository.trendCsaDone(), TrendPoint::getCsaDone,
                (p, v) -> p.setCsaDone(v));

        List<TrendPoint> points = new ArrayList<>();
        YearMonth current = YearMonth.from(LocalDate.now());
        for (int i = window - 1; i >= 0; i--) {
            YearMonth month = current.minusMonths(i);
            // YearMonth.toString() 输出 ISO `yyyy-MM`，避免 WeekYear/WeekField 在 YearMonth 上抛 UnsupportedTemporalTypeException
            String key = month.toString();
            TrendPoint point = byPeriod.getOrDefault(key,
                    new TrendPoint(key, 0L, 0L, 0L, 0L, 0L));
            points.add(point);
        }

        DashboardTrendDto vo = new DashboardTrendDto();
        vo.setMonths(window);
        vo.setPoints(points);
        return vo;
    }

    private void merge(Map<String, TrendPoint> byPeriod, List<TrendPoint> rows,
                       java.util.function.Function<TrendPoint, Long> getter,
                       java.util.function.BiConsumer<TrendPoint, Long> setter) {
        if (rows == null) {
            return;
        }
        for (TrendPoint row : rows) {
            if (row == null || row.getPeriod() == null) {
                continue;
            }
            TrendPoint point = byPeriod.computeIfAbsent(row.getPeriod(),
                    k -> new TrendPoint(k, 0L, 0L, 0L, 0L, 0L));
            setter.accept(point, getter.apply(row) == null ? 0L : getter.apply(row));
        }
    }

    // ---------- 刷新 / 预热 ----------

    /**
     * 手动刷新预热：触发一次总览计算并写操作留痕。读模型即席计算，本方法不长期缓存结果。
     */
    public DashboardOverviewDto refresh(String operator) {
        DashboardOverviewDto snapshot = overview();
        LocalDateTime now = LocalDateTime.now();
        lastRefreshAt.set(now);
        opLogger.log("CONTROL_DASHBOARD", "REFRESH", "dashboard", null,
                "手动刷新内控看板读模型（预热）", snapshot, operator);
        return snapshot;
    }

    public LocalDateTime lastRefreshAt() {
        return lastRefreshAt.get();
    }

    // ---------- 分布映射 ----------

    private static List<NameValue> toNameValue(List<CountGroup> groups,
                                                java.util.function.Function<String, String> labelResolver) {
        List<NameValue> result = new ArrayList<>();
        if (groups == null) {
            return result;
        }
        Map<String, Long> map = new HashMap<>();
        for (CountGroup group : groups) {
            if (group == null) {
                continue;
            }
            map.merge(group.getKeyValue(), group.count(), Long::sum);
        }
        for (Map.Entry<String, Long> entry : map.entrySet()) {
            String code = entry.getKey();
            result.add(new NameValue(code, labelResolver.apply(code), entry.getValue()));
        }
        return result;
    }
}
