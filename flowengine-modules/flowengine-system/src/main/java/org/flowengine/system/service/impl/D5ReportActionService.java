package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.IndIndicator;
import org.flowengine.system.domain.PmDailySnapshot;
import org.flowengine.system.domain.PmProject;
import org.flowengine.system.domain.PmRisk;
import org.flowengine.system.mapper.IndIndicatorMapper;
import org.flowengine.system.mapper.PmDailySnapshotMapper;
import org.flowengine.system.mapper.PmProjectMapper;
import org.flowengine.system.mapper.PmRiskMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 经营报表域 D5 Action 语义：
 * 日报查询与项目汇总均基于真实快照、预算和风险表确定性计算，订阅只生成待确认草稿。
 */
@Service
@RequiredArgsConstructor
public class D5ReportActionService {

    private final D5ActionSupport support;
    private final PmDailySnapshotMapper snapshotMapper;
    private final PmProjectMapper projectMapper;
    private final PmRiskMapper riskMapper;
    private final IndIndicatorMapper indicatorMapper;

    public Map<String, Object> queryDailyReports(Integer statYear, Long deptId, Integer limit) {
        String tenantId = support.requirePermission("pm:report:query");
        int year = statYear == null ? LocalDate.now().getYear() : statYear;
        int max = limit == null || limit < 1 ? 50 : Math.min(limit, 200);
        List<Long> projectIds = null;
        if (deptId != null) {
            projectIds = projectMapper.selectList(new LambdaQueryWrapper<PmProject>()
                    .select(PmProject::getId)
                    .eq(PmProject::getTenantId, tenantId)
                    .eq(PmProject::getDelFlag, "0")
                    .eq(PmProject::getDeptId, deptId)).stream().map(PmProject::getId).toList();
            if (projectIds.isEmpty()) {
                Map<String, Object> empty = D5ActionSupport.result(List.of());
                empty.put("statYear", year);
                empty.put("deptId", deptId);
                return empty;
            }
        }
        List<PmDailySnapshot> snapshots = snapshotMapper.selectList(new LambdaQueryWrapper<PmDailySnapshot>()
                .eq(PmDailySnapshot::getTenantId, tenantId)
                .ge(PmDailySnapshot::getSnapshotDate, LocalDate.of(year, 1, 1))
                .le(PmDailySnapshot::getSnapshotDate, LocalDate.of(year, 12, 31))
                .in(projectIds != null, PmDailySnapshot::getProjectId, projectIds)
                .orderByDesc(PmDailySnapshot::getSnapshotDate)
                .last("LIMIT " + max));
        Map<Long, PmProject> projects = projectIndex(tenantId);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (PmDailySnapshot snapshot : snapshots) {
            PmProject project = projects.get(snapshot.getProjectId());
            Map<String, Object> row = D5ActionSupport.map();
            row.put("snapshot", snapshot);
            row.put("projectName", project == null ? null : project.getName());
            row.put("projectCode", project == null ? null : project.getProjectCode());
            row.put("deptId", project == null ? null : project.getDeptId());
            rows.add(row);
        }
        Map<String, Object> out = D5ActionSupport.result(rows);
        out.put("statYear", year);
        out.put("deptId", deptId);
        return out;
    }

    public Map<String, Object> summarizeReport(Long projectId) {
        String tenantId = support.requirePermission("pm:report:query");
        List<PmProject> projects = projectMapper.selectList(new LambdaQueryWrapper<PmProject>()
                .eq(PmProject::getTenantId, tenantId).eq(PmProject::getDelFlag, "0")
                .eq(projectId != null, PmProject::getId, projectId)
                .orderByAsc(PmProject::getId));
        List<PmDailySnapshot> snapshots = snapshotMapper.selectList(new LambdaQueryWrapper<PmDailySnapshot>()
                .eq(PmDailySnapshot::getTenantId, tenantId)
                .eq(projectId != null, PmDailySnapshot::getProjectId, projectId)
                .orderByDesc(PmDailySnapshot::getSnapshotDate));
        List<PmRisk> risks = riskMapper.selectList(new LambdaQueryWrapper<PmRisk>()
                .eq(PmRisk::getTenantId, tenantId).eq(PmRisk::getDelFlag, "0")
                .eq(projectId != null, PmRisk::getProjectId, projectId));
        List<Map<String, Object>> rows = new ArrayList<>();
        BigDecimal budgetTotal = BigDecimal.ZERO;
        BigDecimal pv = BigDecimal.ZERO;
        BigDecimal ev = BigDecimal.ZERO;
        BigDecimal ac = BigDecimal.ZERO;
        for (PmProject project : projects) {
            PmDailySnapshot latest = latestSnapshot(snapshots, project.getId());
            long openRisks = risks.stream().filter(r -> project.getId().equals(r.getProjectId())
                    && "open".equals(r.getStatus())).count();
            Map<String, Object> row = D5ActionSupport.map();
            row.put("projectId", project.getId());
            row.put("projectName", project.getName());
            row.put("status", project.getStatus());
            row.put("progress", project.getProgress());
            row.put("budgetTotal", nvl(project.getBudgetTotal()));
            row.put("openRisks", openRisks);
            row.put("snapshot", latest);
            rows.add(row);
            budgetTotal = budgetTotal.add(nvl(project.getBudgetTotal()));
            if (latest != null) {
                pv = pv.add(nvl(latest.getPv()));
                ev = ev.add(nvl(latest.getEv()));
                ac = ac.add(nvl(latest.getAc()));
            }
        }
        Map<String, Object> out = D5ActionSupport.result(rows);
        out.put("totals", totals(budgetTotal, pv, ev, ac, risks.size()));
        return out;
    }

    public Map<String, Object> draftReportSubscription(String indicatorId, String channel,
                                                       String cron, String requestKey) {
        String tenantId = support.requirePermission("indicator:subscription:save");
        String id = support.requireText(indicatorId, "indicatorId", "D5_SUBSCRIPTION_INDICATOR_REQUIRED");
        String key = support.requireRequestKey(requestKey);
        IndIndicator indicator = indicatorMapper.selectById(id);
        if (indicator == null || !tenantId.equals(indicator.getTenantId())) {
            throw new ServiceException("[D5_INDICATOR_NOT_FOUND] 指标不存在或跨租户: " + id);
        }
        String ch = channel == null || channel.isBlank() ? "inbox" : channel.trim();
        String frequency = cron == null || cron.isBlank() ? "每日 08:00" : cron.trim();
        Map<String, Object> out = D5ActionSupport.map();
        out.put("id", "D5-SUB-" + draftKey(tenantId, key));
        out.put("status", "DRAFT");
        out.put("requestKey", key);
        out.put("userId", support.actorId());
        out.put("name", indicator.getName() + " · 经营报表订阅");
        out.put("targetType", "指标");
        out.put("targetId", id);
        out.put("targetName", indicator.getName());
        out.put("frequency", frequency);
        out.put("channelsJson", "[\"" + ch + "\"]");
        out.put("enabled", "0");
        out.put("tenantId", tenantId);
        out.put("idempotent", support.alreadyExecuted("d50501.report.subscribe", tenantId, key));
        return out;
    }

    private Map<Long, PmProject> projectIndex(String tenantId) {
        Map<Long, PmProject> index = new LinkedHashMap<>();
        for (PmProject project : projectMapper.selectList(new LambdaQueryWrapper<PmProject>()
                .eq(PmProject::getTenantId, tenantId).eq(PmProject::getDelFlag, "0"))) {
            index.put(project.getId(), project);
        }
        return index;
    }

    private PmDailySnapshot latestSnapshot(List<PmDailySnapshot> snapshots, Long projectId) {
        return snapshots.stream().filter(s -> projectId.equals(s.getProjectId())
                && s.getEv() != null && s.getAc() != null).findFirst().orElse(null);
    }

    private Map<String, Object> totals(BigDecimal budgetTotal, BigDecimal pv, BigDecimal ev,
                                       BigDecimal ac, int riskCount) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("budgetTotal", budgetTotal);
        out.put("pv", pv);
        out.put("ev", ev);
        out.put("ac", ac);
        out.put("riskCount", riskCount);
        out.put("cpi", ratio(ev, ac));
        out.put("spi", ratio(ev, pv));
        return out;
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal ratio(BigDecimal numerator, BigDecimal denominator) {
        if (denominator.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return numerator.divide(denominator, 4, RoundingMode.HALF_UP);
    }

    private static String draftKey(String tenantId, String requestKey) {
        return UUID.nameUUIDFromBytes((tenantId + ":" + requestKey).getBytes(StandardCharsets.UTF_8))
                .toString().substring(0, 12).toUpperCase();
    }
}
