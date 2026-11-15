package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.service.OaTaskMetricService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskMetricDailyPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMetricDailyMapper;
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
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskMetricServiceImpl implements OaTaskMetricService {

    private final CollabTaskMapper taskMapper;
    private final CollabTaskMetricDailyMapper metricMapper;

    public OaTaskMetricServiceImpl(CollabTaskMapper taskMapper, CollabTaskMetricDailyMapper metricMapper) {
        this.taskMapper = taskMapper;
        this.metricMapper = metricMapper;
    }

    @Override
    public int snapshotDaily() {
        LocalDate today = LocalDate.now();
        List<CollabTaskPO> all = taskMapper.selectList(Wrappers.emptyWrapper());
        Map<Long, List<CollabTaskPO>> byProject = all.stream()
                .collect(Collectors.groupingBy(t -> t.getProjectId() == null ? 0L : t.getProjectId()));
        int count = 0;
        count += upsert(today, 0L, all);
        for (Map.Entry<Long, List<CollabTaskPO>> e : byProject.entrySet()) {
            if (e.getKey() != 0L) {
                count += upsert(today, e.getKey(), e.getValue());
            }
        }
        return count;
    }

    private int upsert(LocalDate date, Long projectId, List<CollabTaskPO> tasks) {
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
        CollabTaskMetricDailyPO existing = metricMapper.selectOne(Wrappers.<CollabTaskMetricDailyPO>lambdaQuery()
                .eq(CollabTaskMetricDailyPO::getStatDate, date)
                .eq(CollabTaskMetricDailyPO::getProjectId, projectId));
        if (existing == null) {
            CollabTaskMetricDailyPO po = new CollabTaskMetricDailyPO();
            po.setStatDate(date);
            po.setProjectId(projectId);
            po.setTotal(total);
            po.setDone(done);
            po.setInProgress(inProgress);
            po.setOverdue(overdue);
            po.setCreated(created);
            po.setRemainingHours(remaining);
            po.setCreateTime(LocalDateTime.now());
            metricMapper.insert(po);
        } else {
            existing.setTotal(total);
            existing.setDone(done);
            existing.setInProgress(inProgress);
            existing.setOverdue(overdue);
            existing.setCreated(created);
            existing.setRemainingHours(remaining);
            metricMapper.updateById(existing);
        }
        return 1;
    }

    private boolean isOverdue(CollabTaskPO t) {
        return t.getDueDate() != null && t.getDueDate().isBefore(LocalDateTime.now())
                && !Objects.equals(t.getStatus(), OaTaskStatus.COMPLETED)
                && !Objects.equals(t.getStatus(), OaTaskStatus.CANCELLED)
                && !Objects.equals(t.getStatus(), OaTaskStatus.CLOSED);
    }

    private List<CollabTaskMetricDailyPO> snapshots(Long projectId, int days) {
        LocalDate from = LocalDate.now().minusDays(Math.max(1, days) - 1L);
        return metricMapper.selectList(Wrappers.<CollabTaskMetricDailyPO>lambdaQuery()
                .eq(CollabTaskMetricDailyPO::getProjectId, projectId == null ? 0L : projectId)
                .ge(CollabTaskMetricDailyPO::getStatDate, from)
                .orderByAsc(CollabTaskMetricDailyPO::getStatDate));
    }

    @Override
    public List<Map<String, Object>> burndown(Long projectId, int days) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (CollabTaskMetricDailyPO s : snapshots(projectId, days)) {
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
        for (CollabTaskMetricDailyPO s : snapshots(projectId, days)) {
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
        List<CollabTaskPO> done = taskMapper.selectList(Wrappers.<CollabTaskPO>lambdaQuery()
                .eq(CollabTaskPO::getStatus, OaTaskStatus.COMPLETED)
                .eq(projectId != null, CollabTaskPO::getProjectId, projectId));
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
        List<CollabTaskPO> overdue = taskMapper.selectList(Wrappers.<CollabTaskPO>lambdaQuery()
                        .eq(projectId != null, CollabTaskPO::getProjectId, projectId))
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