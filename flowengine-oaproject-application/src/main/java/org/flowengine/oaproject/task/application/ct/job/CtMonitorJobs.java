package org.flowengine.oaproject.task.application.ct.job;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.oaproject.task.domain.ct.model.MetricDaily;
import org.flowengine.oaproject.task.domain.ct.model.Notify;
import org.flowengine.oaproject.task.domain.ct.model.Risk;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.TaskSet;
import org.flowengine.oaproject.task.domain.ct.repository.DataScope;
import org.flowengine.oaproject.task.domain.ct.repository.JobLockGateway;
import org.flowengine.oaproject.task.domain.ct.repository.MetricDailyRepository;
import org.flowengine.oaproject.task.domain.ct.repository.NotifyRepository;
import org.flowengine.oaproject.task.domain.ct.repository.RiskRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskQuery;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskSetRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 20261116-chenweihua：ct 监控类定时任务（T0-07：提醒/风险扫描/度量快照）
 *
 * <p>可集群标准：每个 Job 先取 PG 事务级咨询锁（多实例互斥，事务结束自动释放），
 * 业务侧再用 mergeKey/水位/upsert 保证幂等。提醒判重一次批量预加载（消 N+1）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CtMonitorJobs {

    private static final Set<String> TERMINAL = Set.of("DONE", "CANCELLED", "VOID");

    private final JobLockGateway lockGateway;
    private final TaskRepository taskRepository;
    private final NotifyRepository notifyRepository;
    private final RiskRepository riskRepository;
    private final MetricDailyRepository metricDailyRepository;
    private final TaskSetRepository taskSetRepository;

    /** 到期提醒：每 10 分钟，未来 1 天内到期且未终态的任务提醒负责人（个人规则 M1 接入） */
    @Scheduled(fixedDelay = 600_000, initialDelay = 60_000)
    @Transactional(rollbackFor = Exception.class)
    public void reminderJob() {
        if (!lockGateway.tryLock("ct_job_reminder")) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        TaskQuery q = new TaskQuery();
        q.setDueFrom(now);
        q.setDueTo(now.plusDays(1));
        q.setPageSize(TaskQuery.MAX_PAGE_SIZE);
        List<Task> due = taskRepository.page(q, DataScope.unrestricted()).rows().stream()
                .filter(t -> !TERMINAL.contains(t.getStatusCode()))
                .filter(t -> t.getOwnerId() != null)
                .toList();
        if (due.isEmpty()) {
            return;
        }
        LocalDate today = LocalDate.now();
        List<String> mergeKeys = due.stream().map(t -> mergeKey(t.getId(), today)).toList();
        Set<String> existing = notifyRepository.existingMergeKeys(mergeKeys);
        int sent = 0;
        for (Task t : due) {
            String key = mergeKey(t.getId(), today);
            if (existing.contains(key)) {
                continue;
            }
            Notify n = new Notify();
            n.setUserId(t.getOwnerId());
            n.setChannel("system");
            n.setLevel(1);
            n.setBizType("task_due");
            n.setBizId(t.getId());
            n.setTitle("任务到期提醒");
            n.setContent("任务「" + t.getTitle() + "」将于 " + t.getDueDate() + " 到期");
            n.setMergeKey(key);
            n.setReadFlag(0);
            n.setTenantId(t.getTenantId());
            notifyRepository.save(n);
            sent++;
        }
        if (sent > 0) {
            log.info("[ct] 到期提醒发送 {} 条（去重后）", sent);
        }
    }

    /** 风险扫描：每日 02:30，逾期任务 upsert 风险记录 */
    @Scheduled(cron = "0 30 2 * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void riskScanJob() {
        if (!lockGateway.tryLock("ct_job_risk_scan")) {
            return;
        }
        TaskQuery q = new TaskQuery();
        q.setOverdueOnly(true);
        q.setPageSize(TaskQuery.MAX_PAGE_SIZE);
        List<Task> overdue = taskRepository.page(q, DataScope.unrestricted()).rows();
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        for (Task t : overdue) {
            int days = (int) ChronoUnit.DAYS.between(t.getDueDate().toLocalDate(), today);
            Risk existing = riskRepository.findOpenByTaskAndType(t.getId(), "overdue");
            Risk r = existing == null ? new Risk() : existing;
            r.setTaskId(t.getId());
            r.setRiskType("overdue");
            r.setRiskLevel(days > 7 ? 3 : days > 3 ? 2 : 1);
            r.setStatus(0);
            r.setOverdueDays(days);
            r.setScanTime(now);
            r.setTenantId(t.getTenantId());
            riskRepository.save(r);
        }
        if (!overdue.isEmpty()) {
            log.info("[ct] 风险扫描处理逾期任务 {} 条", overdue.size());
        }
    }

    /** 度量快照：每日 00:10，按任务集 + 全局(setId=0) upsert 当日统计 */
    @Scheduled(cron = "0 10 0 * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void metricSnapshotJob() {
        if (!lockGateway.tryLock("ct_job_metric_snapshot")) {
            return;
        }
        LocalDate today = LocalDate.now();
        List<Long> setIds = new ArrayList<>();
        setIds.add(0L);
        for (TaskSet s : taskSetRepository.findAll(TaskQuery.MAX_PAGE_SIZE)) {
            setIds.add(s.getId());
        }
        for (Long setId : setIds) {
            TaskQuery q = new TaskQuery();
            if (setId != 0L) {
                q.setSetId(setId);
            }
            TaskRepository.TaskStats stats = taskRepository.statistics(q, DataScope.unrestricted());
            TaskQuery createdQ = new TaskQuery();
            if (setId != 0L) {
                createdQ.setSetId(setId);
            }
            createdQ.setCreatedFrom(today.atStartOfDay());
            createdQ.setCreatedTo(today.plusDays(1).atStartOfDay());
            long created = taskRepository.page(createdQ, DataScope.unrestricted()).total();
            MetricDaily m = new MetricDaily();
            m.setStatDate(today);
            m.setSetId(setId);
            m.setTotal((int) stats.total());
            m.setDone((int) stats.done());
            m.setInProgress((int) stats.inProgress());
            m.setOverdue((int) stats.overdue());
            m.setCreated((int) created);
            m.setTenantId("000000");
            metricDailyRepository.upsert(m);
        }
        log.info("[ct] 度量快照完成，覆盖 {} 个口径", setIds.size());
    }

    private String mergeKey(Long taskId, LocalDate date) {
        return "ct_reminder:" + taskId + ":" + date;
    }
}