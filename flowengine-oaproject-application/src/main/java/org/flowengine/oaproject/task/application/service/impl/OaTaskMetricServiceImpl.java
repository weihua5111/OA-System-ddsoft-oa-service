package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.service.OaTaskMetricService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.domain.model.CollabTaskMetricDaily;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskMetricDailyStorePort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 任务度量服务实现（P2-10）
 *
 * <p>快照每日落 collab_task_metric_daily（燃尽/累积流的历史数据源）；
 * 周期时间与逾期分布走实时查询（口径可由 SQL 复算）。
 *
 */
@Service
public class OaTaskMetricServiceImpl implements OaTaskMetricService {

    private final CollabTaskStorePort taskPort;
    private final CollabTaskMetricDailyStorePort metricPort;

    public OaTaskMetricServiceImpl(CollabTaskStorePort taskPort, CollabTaskMetricDailyStorePort metricPort) {
        this.taskPort = taskPort;
        this.metricPort = metricPort;
    }

    @Override
    public int snapshotDaily() {
        LocalDate today = LocalDate.now();
        List<CollabTask> all = taskPort.selectList(Wrappers.emptyWrapper());
        Map<Long, List<CollabTask>> byProject = all.stream()
                .collect(Collectors.groupingBy(t -> t.getProjectId() == null ? 0L : t.getProjectId()));
        int count = 0;
        count += upsert(today, 0L, all);
        for (Map.Entry<Long, List<CollabTask>> e : byProject.entrySet()) {
            if (e.getKey() != 0L) {
                count += upsert(today, e.getKey(), e.getValue());
            }
        }
        return count;
    }

    private int upsert(LocalDate date, Long projectId, List<CollabTask> tasks) {
        int total = tasks.size();
        int done = (int) tasks.stream().filter(t -> Objects.equals(t.getStatus(), OaTaskStatus.COMPLETED)).count();
        int inProgress = (int) tasks.stream().filter(t -> Objects.equals(t.getStatus(), OaTaskStatus.IN_PROGRESS)).count();
        int overdue = (int) tasks.stream().filter(this::isOverdue).count();
        int created = (int) tasks.stream()
                .filter(t -> t.getCreateTime() != null && t.getCreateTime().toLocalDate().equals(date)).count();
        BigDecimal remaining = tasks.stream()
                .filter(t -> !Objects.equals(t.getStatus(), OaTaskStatus.COMPLETED)
                        && !Objects.equals(t.getStatus(), OaTaskStatus.CANCELLED)
                        && !Objects.equals(t.getStatus(), OaTaskStatus.CLOSED))
                .map(t -> BigDecimal.valueOf(t.getEstHours() == null ? 0 : t.getEstHours()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        CollabTaskMetricDaily existing = metricPort.selectOne(Wrappers.<CollabTaskMetricDaily>query()
                .eq("stat_date", date)
                .eq("project_id", projectId));
        if (existing == null) {
            CollabTaskMetricDaily po = metricPort.create();
            po.setStatDate(date);
            po.setProjectId(projectId);
            po.setTotal(total);
            po.setDone(done);
            po.setInProgress(inProgress);
            po.setOverdue(overdue);
            po.setCreated(created);
            po.setRemainingHours(remaining);
            po.setCreateTime(LocalDateTime.now());
            metricPort.insert(po);
        } else {
            existing.setTotal(total);
            existing.setDone(done);
            existing.setInProgress(inProgress);
            existing.setOverdue(overdue);
            existing.setCreated(created);
            existing.setRemainingHours(remaining);
            metricPort.updateById(existing);
        }
        return 1;
    }

    private boolean isOverdue(CollabTask t) {
        return t.getDueDate() != null && t.getDueDate().isBefore(LocalDateTime.now())
                && !Objects.equals(t.getStatus(), OaTaskStatus.COMPLETED)
                && !Objects.equals(t.getStatus(), OaTaskStatus.CANCELLED)
                && !Objects.equals(t.getStatus(), OaTaskStatus.CLOSED);
    }

    private List<CollabTaskMetricDaily> snapshots(Long projectId, int days) {
        LocalDate from = LocalDate.now().minusDays(Math.max(1, days) - 1L);
        return metricPort.selectList(Wrappers.<CollabTaskMetricDaily>query()
                .eq("project_id", projectId == null ? 0L : projectId)
                .ge("stat_date", from)
                .orderByAsc("stat_date"));
    }

    @Override
    public List<Map<String, Object>> burndown(Long projectId, int days) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (CollabTaskMetricDaily s : snapshots(projectId, days)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", s.getStatDate().toString());
            row.put("remaining", s.getTotal() - s.getDone());
            row.put("remainingHours", s.getRemainingHours());
            out.add(row);
        }
        return out;
    }

    @Override
    public List<Map<String, Object>> cumulativeFlow(Long projectId, int days) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (CollabTaskMetricDaily s : snapshots(projectId, days)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", s.getStatDate().toString());
            row.put("done", s.getDone());
            row.put("inProgress", s.getInProgress());
            row.put("overdue", s.getOverdue());
            row.put("other", Math.max(0, s.getTotal() - s.getDone() - s.getInProgress()));
            out.add(row);
        }
        return out;
    }

    @Override
    public Map<String, Object> cycleTime(Long projectId) {
        List<CollabTask> done = taskPort.selectList(Wrappers.<CollabTask>query()
                .eq("status", OaTaskStatus.COMPLETED)
                .eq(projectId != null, "project_id", projectId));
        List<Long> cycles = done.stream()
                .filter(t -> t.getCompleteTime() != null && t.getCreateTime() != null)
                .map(t -> ChronoUnit.DAYS.between(t.getCreateTime().toLocalDate(), t.getCompleteTime().toLocalDate()))
                .collect(Collectors.toList());
        Map<String, Object> out = new HashMap<>();
        out.put("count", cycles.size());
        out.put("avgDays", cycles.isEmpty() ? 0 : Math.round(cycles.stream().mapToLong(Long::longValue).average().orElse(0) * 10) / 10.0);
        out.put("maxDays", cycles.stream().mapToLong(Long::longValue).max().orElse(0));
        return out;
    }

    @Override
    public Map<String, Object> overdueDistribution(Long projectId) {
        List<CollabTask> overdue = taskPort.selectList(Wrappers.<CollabTask>query()
                        .eq(projectId != null, "project_id", projectId))
                .stream().filter(this::isOverdue).collect(Collectors.toList());
        Map<Long, Long> byOwner = overdue.stream()
                .collect(Collectors.groupingBy(t -> t.getOwnerId() == null ? 0L : t.getOwnerId(), Collectors.counting()));
        Map<Long, Long> byProject = overdue.stream()
                .collect(Collectors.groupingBy(t -> t.getProjectId() == null ? 0L : t.getProjectId(), Collectors.counting()));
        Map<String, Object> out = new HashMap<>();
        out.put("total", overdue.size());
        out.put("byOwner", byOwner);
        out.put("byProject", byProject);
        return out;
    }
}