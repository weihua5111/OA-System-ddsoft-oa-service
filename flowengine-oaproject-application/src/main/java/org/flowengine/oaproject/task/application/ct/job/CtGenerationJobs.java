package org.flowengine.oaproject.task.application.ct.job;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.oaproject.task.domain.ct.model.Progress;
import org.flowengine.oaproject.task.domain.ct.model.Recurrence;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.TaskMember;
import org.flowengine.oaproject.task.domain.ct.model.Worklog;
import org.flowengine.oaproject.task.domain.ct.repository.JobLockGateway;
import org.flowengine.oaproject.task.domain.ct.repository.ProgressRepository;
import org.flowengine.oaproject.task.domain.ct.repository.RecurrenceRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskMemberRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.flowengine.oaproject.task.domain.ct.repository.WorklogRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 20261116-chenweihua：ct 生成类定时任务（T0-07：循环任务生成/日报自动预填）
 *
 * <p>循环生成以 last_gen_date 水位幂等；日报预填以 (author,work_date,task) 判重。
 * 两者均先取事务级咨询锁，多实例不重复生成。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CtGenerationJobs {

    private final JobLockGateway lockGateway;
    private final RecurrenceRepository recurrenceRepository;
    private final TaskRepository taskRepository;
    private final TaskMemberRepository memberRepository;
    private final WorklogRepository worklogRepository;
    private final ProgressRepository progressRepository;

    /** 循环任务生成：每日 00:30，按 freq/interval 匹配今日应生成的规则 */
    @Scheduled(cron = "0 30 0 * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void recurrenceJob() {
        if (!lockGateway.tryLock("ct_job_recurrence")) {
            return;
        }
        LocalDate today = LocalDate.now();
        int generated = 0;
        for (Recurrence rule : recurrenceRepository.findDue(today)) {
            if (!matchesToday(rule, today)) {
                continue;
            }
            Task source = taskRepository.findById(rule.getTaskId());
            if (source == null) {
                continue;
            }
            Task instance = Task.create(source.getTitle(), source.getTypeCode(),
                    source.getOwnerId(), source.getTenantId());
            instance.setTaskNo("CT" + IdWorker.getId());
            // 生成实例的初始态=待开始（创建期初始化，非状态流转，不经状态机）
            instance.setStatusCode("TODO");
            instance.setDescription(source.getDescription());
            instance.setPriority(source.getPriority());
            instance.setSetId(source.getSetId());
            instance.setProjectId(source.getProjectId());
            instance.setDeptId(source.getDeptId());
            instance.setEstHours(source.getEstHours());
            instance.setWeight(source.getWeight());
            instance.setPlanStart(today.atStartOfDay());
            long durationDays = source.getPlanStart() != null && source.getPlanEnd() != null
                    ? Math.max(1, ChronoUnit.DAYS.between(source.getPlanStart().toLocalDate(), source.getPlanEnd().toLocalDate()) + 1)
                    : 1;
            instance.setPlanEnd(today.plusDays(durationDays - 1).atStartOfDay());
            instance.setDueDate(instance.getPlanEnd());
            taskRepository.save(instance);
            TaskMember owner = new TaskMember();
            owner.setTaskId(instance.getId());
            owner.setUserId(source.getOwnerId());
            owner.setRole("OWNER");
            owner.setTenantId(source.getTenantId());
            memberRepository.save(owner);
            rule.setLastGenDate(today);
            recurrenceRepository.save(rule);
            generated++;
        }
        if (generated > 0) {
            log.info("[ct] 循环任务生成 {} 条", generated);
        }
    }

    /** 日报自动预填：每日 06:00，从当日工时生成任务级日报草稿（T1-04 深化动态汇总） */
    @Scheduled(cron = "0 0 6 * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void reportDigestJob() {
        if (!lockGateway.tryLock("ct_job_report_digest")) {
            return;
        }
        LocalDate today = LocalDate.now();
        List<Worklog> logs = worklogRepository.findByWorkDate(today);
        if (logs.isEmpty()) {
            return;
        }
        Map<String, List<Worklog>> groups = logs.stream()
                .collect(Collectors.groupingBy(w -> w.getUserId() + ":" + w.getTaskId()));
        List<Long> taskIds = logs.stream().map(Worklog::getTaskId).distinct().toList();
        Map<Long, Task> tasks = new HashMap<>();
        for (Task t : taskRepository.findByIds(taskIds)) {
            tasks.put(t.getId(), t);
        }
        int created = 0;
        for (List<Worklog> group : groups.values()) {
            Worklog first = group.get(0);
            boolean exists = progressRepository.findByAuthorAndWorkDate(first.getUserId(), today).stream()
                    .anyMatch(p -> first.getTaskId().equals(p.getTaskId()) && "daily".equals(p.getReportKind()));
            if (exists) {
                continue;
            }
            BigDecimal hours = group.stream().map(Worklog::getHours)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            Task task = tasks.get(first.getTaskId());
            String taskTitle = task == null ? "" : task.getTitle();
            String details = group.stream().map(Worklog::getContent)
                    .filter(c -> c != null && !c.isBlank())
                    .collect(Collectors.joining("；"));
            Progress p = new Progress();
            p.setTaskId(first.getTaskId());
            p.setAuthorId(first.getUserId());
            p.setTitle("工作日报 " + today);
            p.setContent("今日在任务「" + taskTitle + "」登记工时 " + hours + " 小时。"
                    + (details.isBlank() ? "" : "工作内容：" + details));
            p.setHealth("GREEN");
            p.setWorkDate(today);
            p.setReportKind("daily");
            p.setReviewStatus(0);
            p.setCreateBy(first.getUserId());
            p.setTenantId(first.getTenantId());
            progressRepository.save(p);
            created++;
        }
        if (created > 0) {
            log.info("[ct] 日报自动预填 {} 条", created);
        }
    }

    private boolean matchesToday(Recurrence rule, LocalDate today) {
        LocalDate last = rule.getLastGenDate();
        int interval = rule.getIntervalNum() == null || rule.getIntervalNum() < 1 ? 1 : rule.getIntervalNum();
        String freq = rule.getFreq() == null ? "daily" : rule.getFreq();
        switch (freq) {
            case "weekly":
                if (rule.getDayOfWeek() == null || today.getDayOfWeek().getValue() != rule.getDayOfWeek()) {
                    return false;
                }
                return last == null || ChronoUnit.WEEKS.between(last, today) >= interval;
            case "monthly":
                if (rule.getDayOfMonth() == null || today.getDayOfMonth() != rule.getDayOfMonth()) {
                    return false;
                }
                return last == null || ChronoUnit.MONTHS.between(last.withDayOfMonth(1), today.withDayOfMonth(1)) >= interval;
            case "yearly":
                if (rule.getDayOfMonth() == null || today.getDayOfMonth() != rule.getDayOfMonth()) {
                    return false;
                }
                return last == null || ChronoUnit.YEARS.between(last.withDayOfYear(1), today.withDayOfYear(1)) >= interval;
            default:
                return last == null || ChronoUnit.DAYS.between(last, today) >= interval;
        }
    }
}