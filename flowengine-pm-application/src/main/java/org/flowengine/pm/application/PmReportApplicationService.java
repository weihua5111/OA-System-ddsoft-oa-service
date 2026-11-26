package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.application.support.PmConfigs;
import org.flowengine.pm.application.support.PmHealthEvaluator;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.PmActivity;
import org.flowengine.pm.domain.model.entity.PmBudgetItem;
import org.flowengine.pm.domain.model.entity.PmCalendar;
import org.flowengine.pm.domain.model.entity.PmCapacity;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.model.entity.PmDailySnapshot;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmLeave;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.flowengine.pm.domain.repository.PmActivityRepository;
import org.flowengine.pm.domain.repository.PmBudgetItemRepository;
import org.flowengine.pm.domain.repository.PmCalendarRepository;
import org.flowengine.pm.domain.repository.PmCapacityRepository;
import org.flowengine.pm.domain.repository.PmCostRecordRepository;
import org.flowengine.pm.domain.repository.PmDailySnapshotRepository;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.flowengine.pm.domain.repository.PmLeaveRepository;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.repository.PmWorklogRepository;
import org.flowengine.pm.domain.service.WorkloadCalculator;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 报表应用服务（20261127-chenweihua，B11，契约 05 §24）
 * <p>
 * 全部只读：项目级报表 requireView；组合仪表盘按列表可见性过滤。
 * CFD/趋势数据源唯一取快照表（iteration_id=0 项目级），不实时重算历史。
 * 周期时间从 transition 活动回放状态停留，数据不足返回空集不报错。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PmReportApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final List<String> CATEGORIES = List.of("todo", "doing", "done", "closed");

    private final PmProjectRepository projectRepository;
    private final PmTaskRepository taskRepository;
    private final PmRiskRepository riskRepository;
    private final PmIssueRepository issueRepository;
    private final PmMilestoneRepository milestoneRepository;
    private final PmWorklogRepository worklogRepository;
    private final PmDailySnapshotRepository snapshotRepository;
    private final PmActivityRepository activityRepository;
    private final PmCostRecordRepository costRecordRepository;
    private final PmBudgetItemRepository budgetItemRepository;
    private final PmCapacityRepository capacityRepository;
    private final PmLeaveRepository leaveRepository;
    private final PmCalendarRepository calendarRepository;
    private final PmPermissionChecker permission;
    private final PmHealthEvaluator healthEvaluator;

    public Map<String, Object> projectDashboard(Long projectId) {
        permission.requireView(projectId);
        PmProject project = permission.requireProject(projectId);
        List<PmTask> tasks = taskRepository.selectByProjectId(projectId);
        LocalDate today = LocalDate.now();
        Map<String, Integer> categoryCounts = new LinkedHashMap<>();
        CATEGORIES.forEach(c -> categoryCounts.put(c, 0));
        int overdue = 0;
        for (PmTask t : tasks) {
            categoryCounts.merge(t.getStatusCategory() == null ? "todo" : t.getStatusCategory(), 1, Integer::sum);
            if (t.getPlannedEnd() != null && t.getPlannedEnd().isBefore(today)
                    && !"done".equals(t.getStatusCategory()) && !"closed".equals(t.getStatusCategory())) {
                overdue++;
            }
        }
        LambdaQueryWrapper<PmRisk> rw = new LambdaQueryWrapper<>();
        rw.eq(PmRisk::getProjectId, projectId).eq(PmRisk::getStatus, "open");
        long openRisks = riskRepository.selectCount(rw);
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        BigDecimal weekHours = approvedHours(projectId, weekStart, today);

        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("progress", project.getProgress() == null ? 0 : project.getProgress());
        kpi.put("taskTotal", tasks.size());
        kpi.put("categoryCounts", categoryCounts);
        kpi.put("overdueTasks", overdue);
        kpi.put("openRisks", openRisks);
        kpi.put("weekHours", weekHours);

        List<Map<String, Object>> trend = snapshotTrend(projectId, today.minusDays(6), today);
        List<Map<String, Object>> memberLoad = memberLoadTop(tasks, today, today.plusDays(6), 5);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("project", project);
        out.put("kpi", kpi);
        out.put("health", healthEvaluator.evaluate(project));
        out.put("milestones", milestoneRepository.selectByProjectId(projectId));
        out.put("trend", trend);
        out.put("memberLoadTop", memberLoad);
        return out;
    }

    public Map<String, Object> portfolioDashboard(Long programId) {
        LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
        w.select(PmProject::getId, PmProject::getName, PmProject::getProgramId, PmProject::getStatus,
                PmProject::getHealth, PmProject::getProgress, PmProject::getBudgetTotal,
                PmProject::getPlannedStart, PmProject::getPlannedEnd, PmProject::getManagerName);
        permission.applyListVisibility(w);
        w.eq(programId != null, PmProject::getProgramId, programId);
        List<PmProject> projects = projectRepository.selectList(w);
        Map<String, Integer> rag = new LinkedHashMap<>();
        rag.put("red", 0);
        rag.put("yellow", 0);
        rag.put("green", 0);
        List<Long> projectIds = projects.stream().map(PmProject::getId).toList();

        Map<Long, BigDecimal> bacByProject = new HashMap<>();
        Map<Long, BigDecimal> acByProject = new HashMap<>();
        if (!projectIds.isEmpty()) {
            LambdaQueryWrapper<PmBudgetItem> bw = new LambdaQueryWrapper<>();
            bw.select(PmBudgetItem::getProjectId, PmBudgetItem::getPlannedAmount);
            bw.in(PmBudgetItem::getProjectId, projectIds);
            for (PmBudgetItem item : budgetItemRepository.selectList(bw)) {
                bacByProject.merge(item.getProjectId(),
                        item.getPlannedAmount() == null ? BigDecimal.ZERO : item.getPlannedAmount(), BigDecimal::add);
            }
            LambdaQueryWrapper<PmCostRecord> cw = new LambdaQueryWrapper<>();
            cw.select(PmCostRecord::getProjectId, PmCostRecord::getAmount);
            cw.in(PmCostRecord::getProjectId, projectIds);
            for (PmCostRecord cost : costRecordRepository.selectList(cw)) {
                acByProject.merge(cost.getProjectId(),
                        cost.getAmount() == null ? BigDecimal.ZERO : cost.getAmount(), BigDecimal::add);
            }
        }
        BigDecimal weighted = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        BigDecimal totalBac = BigDecimal.ZERO;
        BigDecimal totalAc = BigDecimal.ZERO;
        List<Map<String, Object>> projectRows = new ArrayList<>();
        for (PmProject p : projects) {
            String health = p.getHealth() == null ? "green" : p.getHealth();
            rag.merge(health, 1, Integer::sum);
            int progress = p.getProgress() == null ? 0 : p.getProgress();
            // 权重=项目预算；无预算退化工期天数（缺日期再退化 1，保证等权参与）
            BigDecimal weight = p.getBudgetTotal() != null && p.getBudgetTotal().signum() > 0
                    ? p.getBudgetTotal() : BigDecimal.valueOf(durationDays(p));
            weighted = weighted.add(weight.multiply(BigDecimal.valueOf(progress)));
            weightSum = weightSum.add(weight);
            BigDecimal bac = bacByProject.getOrDefault(p.getId(), BigDecimal.ZERO);
            if (bac.signum() == 0 && p.getBudgetTotal() != null) {
                bac = p.getBudgetTotal();
            }
            BigDecimal ac = acByProject.getOrDefault(p.getId(), BigDecimal.ZERO);
            totalBac = totalBac.add(bac);
            totalAc = totalAc.add(ac);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", String.valueOf(p.getId()));
            row.put("name", p.getName());
            row.put("status", p.getStatus());
            row.put("health", health);
            row.put("progress", progress);
            row.put("managerName", p.getManagerName());
            row.put("plannedEnd", p.getPlannedEnd());
            row.put("bac", bac);
            row.put("ac", ac);
            projectRows.add(row);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("projectCount", projects.size());
        out.put("ragDistribution", rag);
        out.put("weightedProgress", weightSum.signum() == 0 ? 0
                : weighted.divide(weightSum, 0, RoundingMode.HALF_UP).intValue());
        out.put("totalBac", totalBac);
        out.put("totalAc", totalAc);
        out.put("budgetExecutionRate", totalBac.signum() == 0 ? null
                : totalAc.multiply(BigDecimal.valueOf(100)).divide(totalBac, 1, RoundingMode.HALF_UP));
        out.put("projects", projectRows);
        Map<Long, String> projectNames = new HashMap<>();
        for (PmProject p : projects) {
            projectNames.put(p.getId(), p.getName());
        }
        out.put("milestones", upcomingMilestones(projectIds, projectNames));
        out.put("resourceHeat", resourceHeat(projectIds));
        return out;
    }

    public List<Map<String, Object>> cfd(Long projectId, String dateFrom, String dateTo) {
        permission.requireView(projectId);
        LocalDate from = parseDate(dateFrom);
        LocalDate to = parseDate(dateTo);
        if (from != null && to != null && from.isAfter(to)) {
            throw new ServiceException("开始日期不能晚于结束日期");
        }
        LambdaQueryWrapper<PmDailySnapshot> w = new LambdaQueryWrapper<>();
        w.eq(PmDailySnapshot::getProjectId, projectId).eq(PmDailySnapshot::getIterationId, 0L);
        w.ge(from != null, PmDailySnapshot::getSnapshotDate, from);
        w.le(to != null, PmDailySnapshot::getSnapshotDate, to);
        w.orderByAsc(PmDailySnapshot::getSnapshotDate);
        List<Map<String, Object>> out = new ArrayList<>();
        for (PmDailySnapshot s : snapshotRepository.selectList(w)) {
            Map<String, Integer> counts = parseStatusCounts(s.getStatusCountsJson());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", s.getSnapshotDate());
            CATEGORIES.forEach(c -> row.put(c, counts.getOrDefault(c, 0)));
            out.add(row);
        }
        return out;
    }

    /** 周期时间：transition 活动回放每任务状态停留时长按类别聚合；无数据返回空集 */
    public List<Map<String, Object>> cycleTime(Long projectId) {
        permission.requireView(projectId);
        PmProject project = permission.requireProject(projectId);
        LambdaQueryWrapper<PmActivity> aw = new LambdaQueryWrapper<>();
        aw.eq(PmActivity::getProjectId, projectId).eq(PmActivity::getTargetType, "task")
                .eq(PmActivity::getAction, "transition").orderByAsc(PmActivity::getCreateTime);
        List<PmActivity> acts = activityRepository.selectList(aw);
        if (acts.isEmpty()) {
            return List.of();
        }
        Map<Long, PmTask> taskById = new HashMap<>();
        for (PmTask t : taskRepository.selectByProjectId(projectId)) {
            taskById.put(t.getId(), t);
        }
        Map<String, String> categoryByStatus = statusCategoryMap(project);
        Map<Long, List<PmActivity>> byTask = new LinkedHashMap<>();
        for (PmActivity a : acts) {
            byTask.computeIfAbsent(a.getTargetId(), k -> new ArrayList<>()).add(a);
        }
        Map<String, List<Double>> samples = new LinkedHashMap<>();
        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<Long, List<PmActivity>> e : byTask.entrySet()) {
            PmTask task = taskById.get(e.getKey());
            if (task == null) {
                continue;
            }
            LocalDateTime prevTime = task.getCreateTime();
            String lastAfter = null;
            for (PmActivity a : e.getValue()) {
                Map<String, Object> diff = statusDiff(a.getFieldDiffs());
                if (diff == null) {
                    continue;
                }
                String before = str(diff.get("before"));
                String after = str(diff.get("after"));
                if (before != null && prevTime != null && a.getCreateTime() != null) {
                    addSample(samples, categoryByStatus.get(before), prevTime, a.getCreateTime());
                }
                prevTime = a.getCreateTime();
                lastAfter = after;
            }
            // 末段仍停留在原状态且未完结：右截断到当前时刻
            if (lastAfter != null && lastAfter.equals(task.getStatus()) && prevTime != null) {
                String category = categoryByStatus.getOrDefault(lastAfter, task.getStatusCategory());
                if ("todo".equals(category) || "doing".equals(category)) {
                    addSample(samples, category, prevTime, now);
                }
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (String category : CATEGORIES) {
            List<Double> values = samples.get(category);
            if (values == null || values.isEmpty()) {
                continue;
            }
            double sum = 0;
            double min = Double.MAX_VALUE;
            double max = 0;
            int[] buckets = new int[5];
            for (double v : values) {
                sum += v;
                min = Math.min(min, v);
                max = Math.max(max, v);
                buckets[v <= 1 ? 0 : v <= 3 ? 1 : v <= 7 ? 2 : v <= 14 ? 3 : 4]++;
            }
            String[] labels = {"0-1天", "1-3天", "3-7天", "7-14天", "14天以上"};
            List<Map<String, Object>> distribution = new ArrayList<>();
            for (int i = 0; i < labels.length; i++) {
                Map<String, Object> b = new LinkedHashMap<>();
                b.put("range", labels[i]);
                b.put("count", buckets[i]);
                distribution.add(b);
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("category", category);
            row.put("samples", values.size());
            row.put("avgDays", BigDecimal.valueOf(sum / values.size()).setScale(1, RoundingMode.HALF_UP));
            row.put("minDays", BigDecimal.valueOf(min).setScale(1, RoundingMode.HALF_UP));
            row.put("maxDays", BigDecimal.valueOf(max).setScale(1, RoundingMode.HALF_UP));
            row.put("distribution", distribution);
            out.add(row);
        }
        return out;
    }

    public Map<String, Object> weekly(Long projectId, String weekStart) {
        permission.requireView(projectId);
        PmProject project = permission.requireProject(projectId);
        LocalDate monday = parseDate(weekStart);
        if (monday == null) {
            monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        } else if (monday.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new ServiceException("weekStart 必须是周一日期");
        }
        LocalDate sunday = monday.plusDays(6);
        LocalDateTime weekFrom = monday.atStartOfDay();
        LocalDateTime weekTo = sunday.plusDays(1).atStartOfDay();
        List<PmTask> tasks = taskRepository.selectByProjectId(projectId);
        List<PmTask> completed = new ArrayList<>();
        List<PmTask> inProgress = new ArrayList<>();
        List<PmTask> nextWeekDue = new ArrayList<>();
        for (PmTask t : tasks) {
            if (t.getActualEnd() != null && !t.getActualEnd().isBefore(weekFrom) && t.getActualEnd().isBefore(weekTo)) {
                completed.add(t);
            }
            if ("doing".equals(t.getStatusCategory())) {
                inProgress.add(t);
            }
            boolean unfinished = !"done".equals(t.getStatusCategory()) && !"closed".equals(t.getStatusCategory());
            if (unfinished && t.getPlannedEnd() != null
                    && !t.getPlannedEnd().isBefore(monday.plusDays(7)) && !t.getPlannedEnd().isAfter(sunday.plusDays(7))) {
                nextWeekDue.add(t);
            }
        }
        LambdaQueryWrapper<PmRisk> rw = new LambdaQueryWrapper<>();
        rw.eq(PmRisk::getProjectId, projectId).ge(PmRisk::getCreateTime, weekFrom).lt(PmRisk::getCreateTime, weekTo);
        List<PmRisk> newRisks = riskRepository.selectList(rw);
        LambdaQueryWrapper<PmIssue> iw = new LambdaQueryWrapper<>();
        iw.eq(PmIssue::getProjectId, projectId).ge(PmIssue::getCreateTime, weekFrom).lt(PmIssue::getCreateTime, weekTo);
        List<PmIssue> newIssues = issueRepository.selectList(iw);
        BigDecimal totalHours = approvedHours(projectId, monday, sunday);

        StringBuilder md = new StringBuilder();
        md.append("# ").append(project.getName()).append(" 周报（").append(monday).append(" ~ ").append(sunday).append("）\n\n");
        md.append("## 本周完成（").append(completed.size()).append("）\n");
        for (PmTask t : completed) {
            md.append("- ").append(taskLabel(t)).append("，完成于 ").append(t.getActualEnd().toLocalDate()).append("\n");
        }
        md.append("\n## 进行中（").append(inProgress.size()).append("）\n");
        for (PmTask t : inProgress) {
            md.append("- ").append(taskLabel(t)).append("，进度 ").append(t.getProgress() == null ? 0 : t.getProgress()).append("%\n");
        }
        md.append("\n## 新增风险（").append(newRisks.size()).append("）\n");
        for (PmRisk r : newRisks) {
            md.append("- ").append(r.getRiskCode() == null ? "" : r.getRiskCode() + " ")
                    .append(r.getDescription()).append("（").append(r.getLevel() == null ? "-" : r.getLevel()).append("）\n");
        }
        md.append("\n## 新增问题（").append(newIssues.size()).append("）\n");
        for (PmIssue i : newIssues) {
            md.append("- ").append(i.getIssueCode() == null ? "" : i.getIssueCode() + " ").append(i.getTitle()).append("\n");
        }
        md.append("\n## 工时合计\n本周已通过工时 ").append(totalHours.stripTrailingZeros().toPlainString()).append(" h\n");
        md.append("\n## 下周到期（").append(nextWeekDue.size()).append("）\n");
        for (PmTask t : nextWeekDue) {
            md.append("- ").append(taskLabel(t)).append("，计划完成 ").append(t.getPlannedEnd()).append("\n");
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("weekStart", monday);
        stats.put("weekEnd", sunday);
        stats.put("completed", completed.size());
        stats.put("inProgress", inProgress.size());
        stats.put("newRisks", newRisks.size());
        stats.put("newIssues", newIssues.size());
        stats.put("totalHours", totalHours);
        stats.put("nextWeekDue", nextWeekDue.size());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("markdown", md.toString());
        out.put("stats", stats);
        return out;
    }

    public Map<String, Object> healthDetail(Long projectId) {
        permission.requireView(projectId);
        return healthEvaluator.evaluate(permission.requireProject(projectId));
    }

    private BigDecimal approvedHours(Long projectId, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmWorklog> w = new LambdaQueryWrapper<>();
        w.select(PmWorklog::getHours);
        w.eq(PmWorklog::getProjectId, projectId).eq(PmWorklog::getStatus, "approved");
        w.ge(PmWorklog::getWorkDate, from).le(PmWorklog::getWorkDate, to);
        return worklogRepository.selectList(w).stream()
                .map(l -> l.getHours() == null ? BigDecimal.ZERO : l.getHours())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<Map<String, Object>> snapshotTrend(Long projectId, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmDailySnapshot> w = new LambdaQueryWrapper<>();
        w.eq(PmDailySnapshot::getProjectId, projectId).eq(PmDailySnapshot::getIterationId, 0L);
        w.ge(PmDailySnapshot::getSnapshotDate, from).le(PmDailySnapshot::getSnapshotDate, to);
        w.orderByAsc(PmDailySnapshot::getSnapshotDate);
        List<Map<String, Object>> out = new ArrayList<>();
        for (PmDailySnapshot s : snapshotRepository.selectList(w)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", s.getSnapshotDate());
            row.put("remainingHours", s.getRemainingHours());
            row.put("totalHours", s.getTotalHours());
            row.put("remainingPoints", s.getRemainingPoints());
            row.put("totalPoints", s.getTotalPoints());
            row.put("progress", s.getProgress());
            row.put("health", s.getHealth());
            row.put("statusCounts", parseStatusCounts(s.getStatusCountsJson()));
            out.add(row);
        }
        return out;
    }

    /** 成员负载 TopN：未来 7 日窗口，利用率=Σ负载/Σ容量 */
    private List<Map<String, Object>> memberLoadTop(List<PmTask> tasks, LocalDate from, LocalDate to, int limit) {
        List<PmTask> active = tasks.stream()
                .filter(t -> t.getAssigneeId() != null && intersects(t, from, to))
                .toList();
        Map<Long, List<WorkloadCalculator.DayLoad>> loads = dailyLoads(active, from, to);
        Map<Long, String> names = new HashMap<>();
        for (PmTask t : active) {
            names.putIfAbsent(t.getAssigneeId(), t.getAssigneeName());
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        loads.forEach((userId, days) -> {
            BigDecimal load = BigDecimal.ZERO;
            BigDecimal cap = BigDecimal.ZERO;
            int redDays = 0;
            for (WorkloadCalculator.DayLoad d : days) {
                load = load.add(d.load());
                cap = cap.add(d.capacity());
                if ("red".equals(d.level())) {
                    redDays++;
                }
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("userId", String.valueOf(userId));
            row.put("userName", names.get(userId));
            row.put("utilization", cap.signum() == 0 ? null
                    : load.multiply(BigDecimal.valueOf(100)).divide(cap, 1, RoundingMode.HALF_UP));
            row.put("redDays", redDays);
            rows.add(row);
        });
        rows.sort((a, b) -> utilizationOf(b).compareTo(utilizationOf(a)));
        return rows.size() > limit ? rows.subList(0, limit) : rows;
    }

    private BigDecimal utilizationOf(Map<String, Object> row) {
        Object u = row.get("utilization");
        return u == null ? BigDecimal.valueOf(-1) : (BigDecimal) u;
    }

    private List<Map<String, Object>> upcomingMilestones(List<Long> projectIds, Map<Long, String> projectNames) {
        if (projectIds.isEmpty()) {
            return List.of();
        }
        LocalDate today = LocalDate.now();
        LambdaQueryWrapper<PmMilestone> w = new LambdaQueryWrapper<>();
        w.in(PmMilestone::getProjectId, projectIds);
        w.ge(PmMilestone::getPlannedDate, today).le(PmMilestone::getPlannedDate, today.plusDays(30));
        w.isNull(PmMilestone::getActualDate);
        w.orderByAsc(PmMilestone::getPlannedDate);
        List<Map<String, Object>> out = new ArrayList<>();
        for (PmMilestone m : milestoneRepository.selectList(w)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", String.valueOf(m.getId()));
            row.put("projectId", String.valueOf(m.getProjectId()));
            row.put("projectName", projectNames.get(m.getProjectId()));
            row.put("name", m.getName());
            row.put("plannedDate", m.getPlannedDate());
            row.put("ownerName", m.getOwnerName());
            row.put("acceptanceStatus", m.getAcceptanceStatus());
            out.add(row);
        }
        return out;
    }

    /** 资源热力：可见项目未来 7 日负载红人数 */
    private Map<String, Object> resourceHeat(List<Long> projectIds) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("redUsers", 0);
        out.put("heat", List.of());
        if (projectIds.isEmpty()) {
            return out;
        }
        LocalDate from = LocalDate.now();
        LocalDate to = from.plusDays(6);
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.select(PmTask::getId, PmTask::getProjectId, PmTask::getAssigneeId, PmTask::getAssigneeName,
                PmTask::getStatusCategory, PmTask::getPlannedStart, PmTask::getPlannedEnd,
                PmTask::getRemainingHours, PmTask::getEstimatedHours, PmTask::getPriority, PmTask::getTotalFloat);
        w.in(PmTask::getProjectId, projectIds);
        w.isNotNull(PmTask::getAssigneeId);
        w.notIn(PmTask::getStatusCategory, List.of("done", "closed"));
        w.isNotNull(PmTask::getPlannedStart).isNotNull(PmTask::getPlannedEnd);
        w.le(PmTask::getPlannedStart, to).ge(PmTask::getPlannedEnd, from);
        List<PmTask> tasks = taskRepository.selectList(w);
        Map<Long, List<WorkloadCalculator.DayLoad>> loads = dailyLoads(tasks, from, to);
        Map<Long, String> names = new HashMap<>();
        for (PmTask t : tasks) {
            names.putIfAbsent(t.getAssigneeId(), t.getAssigneeName());
        }
        List<Map<String, Object>> heat = new ArrayList<>();
        for (Map.Entry<Long, List<WorkloadCalculator.DayLoad>> e : loads.entrySet()) {
            int redDays = (int) e.getValue().stream().filter(d -> "red".equals(d.level())).count();
            if (redDays == 0) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("userId", String.valueOf(e.getKey()));
            row.put("userName", names.get(e.getKey()));
            row.put("redDays", redDays);
            heat.add(row);
        }
        heat.sort((a, b) -> Integer.compare((Integer) b.get("redDays"), (Integer) a.get("redDays")));
        out.put("redUsers", heat.size());
        out.put("heat", heat);
        return out;
    }

    /** 跨项目负载组装：容量/请假/节假日一次取回，避免 N+1 */
    private Map<Long, List<WorkloadCalculator.DayLoad>> dailyLoads(List<PmTask> tasks, LocalDate from, LocalDate to) {
        Set<Long> userIds = new HashSet<>();
        List<WorkloadCalculator.Assign> assigns = new ArrayList<>();
        for (PmTask t : tasks) {
            if (t.getAssigneeId() == null || !intersects(t, from, to)) {
                continue;
            }
            userIds.add(t.getAssigneeId());
            BigDecimal remaining = t.getRemainingHours() != null ? t.getRemainingHours() : t.getEstimatedHours();
            assigns.add(new WorkloadCalculator.Assign(t.getId(), t.getAssigneeId(), t.getPlannedStart(),
                    t.getPlannedEnd(), remaining, t.getPriority(), t.getTotalFloat() == null ? 0 : t.getTotalFloat()));
        }
        if (assigns.isEmpty()) {
            return Map.of();
        }
        Map<Long, BigDecimal> weeklyHours = new HashMap<>();
        LambdaQueryWrapper<PmCapacity> cw = new LambdaQueryWrapper<>();
        cw.in(PmCapacity::getUserId, userIds);
        for (PmCapacity c : capacityRepository.selectList(cw)) {
            weeklyHours.put(c.getUserId(), c.getWeeklyHours());
        }
        Map<Long, Map<LocalDate, BigDecimal>> leave = new HashMap<>();
        LambdaQueryWrapper<PmLeave> lw = new LambdaQueryWrapper<>();
        lw.in(PmLeave::getUserId, userIds);
        lw.ge(PmLeave::getLeaveDate, from).le(PmLeave::getLeaveDate, to);
        for (PmLeave l : leaveRepository.selectList(lw)) {
            leave.computeIfAbsent(l.getUserId(), k -> new HashMap<>())
                    .merge(l.getLeaveDate(), l.getHours() == null ? BigDecimal.ZERO : l.getHours(), BigDecimal::add);
        }
        return new WorkloadCalculator(holidays(from, to)).dailyLoads(assigns, weeklyHours, leave, from, to);
    }

    private Set<LocalDate> holidays(LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmCalendar> w = new LambdaQueryWrapper<>();
        w.select(PmCalendar::getCalDate);
        w.ne(PmCalendar::getDayType, "workday");
        w.ge(PmCalendar::getCalDate, from).le(PmCalendar::getCalDate, to);
        Set<LocalDate> out = new HashSet<>();
        for (PmCalendar c : calendarRepository.selectList(w)) {
            out.add(c.getCalDate());
        }
        return out;
    }

    private boolean intersects(PmTask t, LocalDate from, LocalDate to) {
        return t.getPlannedStart() != null && t.getPlannedEnd() != null
                && !t.getPlannedStart().isAfter(to) && !t.getPlannedEnd().isBefore(from)
                && !"done".equals(t.getStatusCategory()) && !"closed".equals(t.getStatusCategory());
    }

    private long durationDays(PmProject p) {
        if (p.getPlannedStart() == null || p.getPlannedEnd() == null) {
            return 1;
        }
        return Math.max(ChronoUnit.DAYS.between(p.getPlannedStart(), p.getPlannedEnd()) + 1, 1);
    }

    private Map<String, String> statusCategoryMap(PmProject project) {
        Map<String, String> out = new HashMap<>();
        try {
            PmConfigModel config = PmConfigs.parse(project.getConfigJson());
            if (config.getWorkflow() != null) {
                config.getWorkflow().values().forEach(wf -> {
                    if (wf.getStatuses() != null) {
                        wf.getStatuses().forEach(s -> out.put(s.getKey(), s.getCategory()));
                    }
                });
            }
        } catch (Exception e) {
            // 配置异常时回放退化：仅能按任务当前类别归集
        }
        return out;
    }

    private Map<String, Integer> parseStatusCounts(String json) {
        Map<String, Integer> out = new HashMap<>();
        if (json == null || json.isBlank()) {
            return out;
        }
        try {
            Map<String, Object> raw = MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {
            });
            raw.forEach((k, v) -> {
                if (v instanceof Number n) {
                    out.put(k, n.intValue());
                }
            });
        } catch (Exception e) {
            log.warn("[PmReport] 快照状态计数解析失败：{}", e.getMessage());
        }
        return out;
    }

    private Map<String, Object> statusDiff(String fieldDiffs) {
        if (fieldDiffs == null || fieldDiffs.isBlank()) {
            return null;
        }
        try {
            List<Map<String, Object>> diffs = MAPPER.readValue(fieldDiffs, new TypeReference<List<Map<String, Object>>>() {
            });
            for (Map<String, Object> d : diffs) {
                if ("status".equals(d.get("field"))) {
                    return d;
                }
            }
        } catch (Exception e) {
            log.warn("[PmReport] 活动 diff 解析失败：{}", e.getMessage());
        }
        return null;
    }

    private void addSample(Map<String, List<Double>> samples, String category, LocalDateTime from, LocalDateTime to) {
        if (category == null || from == null || to == null || to.isBefore(from)) {
            return;
        }
        double days = Duration.between(from, to).toMinutes() / 60.0 / 24.0;
        samples.computeIfAbsent(category, k -> new ArrayList<>()).add(days);
    }

    private String taskLabel(PmTask t) {
        String code = t.getTaskCode() == null ? "" : "[" + t.getTaskCode() + "] ";
        String assignee = t.getAssigneeName() == null ? "未指派" : t.getAssigneeName();
        return code + t.getTitle() + "（" + assignee + "）";
    }

    private String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(s.trim());
        } catch (Exception e) {
            throw new ServiceException("日期格式错误（应为 yyyy-MM-dd）：" + s);
        }
    }
}