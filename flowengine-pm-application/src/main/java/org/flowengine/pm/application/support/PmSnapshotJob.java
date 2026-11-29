package org.flowengine.pm.application.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.application.support.PmConfigs;
import org.flowengine.pm.domain.service.WorkflowValidator;
import org.flowengine.pm.domain.service.LexoRank;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.model.entity.PmDailySnapshot;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmIteration;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmRecycle;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmCostRecordRepository;
import org.flowengine.pm.domain.repository.PmDailySnapshotRepository;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.flowengine.pm.domain.repository.PmIterationRepository;
import org.flowengine.pm.domain.repository.PmNotificationRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmRecycleRepository;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.service.EvmCalculator;
import org.flowengine.pm.domain.service.ProgressRollup;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * PM 每日快照与定时任务（20261127-chenweihua，B10）
 * <p>
 * 02:00 快照（active 项目 + active 迭代，幂等先查后插）；08:30 任务到期 T-3/T-1/逾期提醒；
 * 08:40 问题超期升级；03:00 回收站 30 天物理清理。
 * 多实例防重：Redis setIfAbsent 日锁；所有异常 catch 记日志不抛，避免调度线程死亡。
 * 无登录态上下文：租户拦截器回落默认租户，快照 tenant_id 显式取项目行。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PmSnapshotJob {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final String JOB_ACTOR = "system";

    private final PmProjectRepository projectRepository;
    private final PmTaskRepository taskRepository;
    private final PmRiskRepository riskRepository;
    private final PmIssueRepository issueRepository;
    private final PmIterationRepository iterationRepository;
    private final PmCostRecordRepository costRecordRepository;
    private final PmDailySnapshotRepository snapshotRepository;
    private final PmNotificationRepository notificationRepository;
    private final PmRecycleRepository recycleRepository;
    private final PmNoticeSender noticeSender;
    private final PmActivityRecorder activityRecorder;
    private final PmHealthEvaluator healthEvaluator;
    private final PmJobRunner jobRunner;
    private final EvmCalculator evmCalculator = new EvmCalculator();
    private final ProgressRollup progressRollup = new ProgressRollup();

    // ===================== ① 每日 02:00 快照 =====================

    @Scheduled(cron = "0 0 2 * * ?")
    public void dailySnapshot() {
        try {
            if (!jobRunner.begin("snapshot")) {
                return;
            }
            LocalDate today = LocalDate.now();
            LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
            w.eq(PmProject::getStatus, "active");
            List<PmProject> projects = projectRepository.selectList(w);
            int done = 0;
            for (PmProject p : projects) {
                try {
                    snapshotProject(p, today);
                    done++;
                } catch (Exception e) {
                    log.error("[PmSnapshot] 项目快照失败 projectId={}", p.getId(), e);
                }
            }
            jobRunner.finish("snapshot", null);
            log.info("[PmSnapshot] 每日快照完成：{}/{} 个项目", done, projects.size());
        } catch (Exception e) {
            jobRunner.finish("snapshot", e);
            log.error("[PmSnapshot] 每日快照任务失败", e);
        }
    }

    /**
     * 20261127-chenweihua：EAC>BAC×1.1 自动生成纠偏任务并指派 PM（FR-11.3）。
     * 幂等：external_id=auto-corrective-{projectId} 唯一，存在即跳过；每日 02:30 跑。
     */
    @Scheduled(cron = "0 30 2 * * ?")
    public void correctiveCheck() {
        try {
            if (!jobRunner.begin("corrective")) {
                return;
            }
            LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
            w.eq(PmProject::getStatus, "active");
            for (PmProject p : projectRepository.selectList(w)) {
                try {
                    Map<String, Object> health = healthEvaluator.evaluate(p);
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> dims = (List<Map<String, Object>>) health.get("dimensions");
                    if (dims == null) {
                        continue;
                    }
                    for (Map<String, Object> dim : dims) {
                        if (!"cost".equals(dim.get("dim"))) {
                            continue;
                        }
                        @SuppressWarnings("unchecked")
                        Map<String, Object> metrics = (Map<String, Object>) dim.get("metrics");
                        Object eac = metrics.get("eac");
                        Object bac = metrics.get("bac");
                        if (!(eac instanceof BigDecimal) || !(bac instanceof BigDecimal)) {
                            continue;
                        }
                        BigDecimal eacVal = (BigDecimal) eac;
                        BigDecimal bacVal = (BigDecimal) bac;
                        if (bacVal.signum() <= 0 || eacVal.compareTo(bacVal.multiply(new BigDecimal("1.1"))) <= 0) {
                            continue;
                        }
                        String externalId = "auto-corrective-" + p.getId();
                        LambdaQueryWrapper<PmTask> tw = new LambdaQueryWrapper<>();
                        tw.eq(PmTask::getProjectId, p.getId()).eq(PmTask::getExternalId, externalId);
                        if (taskRepository.selectCount(tw) > 0) {
                            continue;
                        }
                        createCorrectiveTask(p, eacVal, bacVal, externalId);
                    }
                } catch (Exception e) {
                    log.error("[PmSnapshot] 纠偏检查失败 projectId={}", p.getId(), e);
                }
            }
            jobRunner.finish("corrective", null);
        } catch (Exception e) {
            jobRunner.finish("corrective", e);
            log.error("[PmSnapshot] 纠偏检查任务失败", e);
        }
    }

    private void createCorrectiveTask(PmProject p, BigDecimal eac, BigDecimal bac, String externalId) {
        PmProject patch = new PmProject();
        patch.setId(p.getId());
        patch.setTaskSeq((p.getTaskSeq() == null ? 0 : p.getTaskSeq()) + 1);
        patch.setUpdateBy(JOB_ACTOR);
        patch.setUpdateTime(LocalDateTime.now());
        if (projectRepository.updateWithVersion(patch, p.getVersion()) == 0) {
            return;
        }
        String statusKey = "todo";
        String category = "todo";
        try {
            PmConfigModel config = PmConfigs.parse(p.getConfigJson());
            PmConfigModel.Status initial = new WorkflowValidator().initialStatus(config, "task");
            statusKey = initial.getKey();
            category = initial.getCategory();
        } catch (Exception e) {
            log.warn("[PmSnapshot] 纠偏任务取初始状态失败，用缺省 projectId={}", p.getId());
        }
        PmTask t = new PmTask();
        t.setProjectId(p.getId());
        t.setTaskNo(patch.getTaskSeq());
        t.setTaskCode(p.getProjectKey() + "-" + patch.getTaskSeq());
        t.setTitle("预算超支纠偏（EAC " + eac.setScale(0, RoundingMode.HALF_UP) + " > BAC " + bac.setScale(0, RoundingMode.HALF_UP) + " ×1.1）");
        t.setItemType("task");
        t.setLevel(1);
        t.setPath("/");
        t.setSortNo(patch.getTaskSeq());
        t.setRank(LexoRank.initial(patch.getTaskSeq()));
        t.setStatus(statusKey);
        t.setStatusCategory(category);
        t.setPriority("P0");
        t.setAssigneeId(p.getManagerId());
        t.setAssigneeName(p.getManagerName());
        t.setCreatorName(JOB_ACTOR);
        t.setEstimatedHours(BigDecimal.ZERO);
        t.setRemainingHours(BigDecimal.ZERO);
        t.setConsumedHours(BigDecimal.ZERO);
        t.setProgress(0);
        t.setDurationDays(1);
        t.setIsMilestone("0");
        t.setConstraintType("asap");
        t.setChangeFreeze("0");
        t.setExternalId(externalId);
        t.setDescription("系统检测到完工预测超预算 10% 以上，请分析偏差原因并制定纠偏措施（变更/范围调整/资源优化）。");
        t.setVersion(0);
        t.setTenantId(p.getTenantId());
        t.setCreateBy(JOB_ACTOR);
        t.setCreateTime(LocalDateTime.now());
        t.setDelFlag("0");
        taskRepository.insert(t);
        PmTask pathPatch = new PmTask();
        pathPatch.setId(t.getId());
        pathPatch.setPath("/" + t.getId() + "/");
        taskRepository.updateWithVersion(pathPatch, null);
        log.info("[PmSnapshot] 已生成纠偏任务 projectId={} taskId={}", p.getId(), t.getId());
    }

    private void snapshotProject(PmProject p, LocalDate today) {
        List<PmTask> tasks = taskRepository.selectByProjectId(p.getId());
        List<PmTask> leaves = leavesOf(tasks);
        List<PmRisk> risks = riskRepository.selectByProjectId(p.getId());
        List<PmIssue> issues = issueRepository.selectByProjectId(p.getId());
        EvmCalculator.Evm evm = computeEvm(p, leaves, today);
        int progress = progressRollup.rollup(tasks).projectProgress();
        String health = (String) healthEvaluator.evaluate(p, tasks, risks, issues, evm).get("health");

        // 项目级行（iteration_id=0）：幂等先查同日同项目
        if (!snapshotExists(p.getId(), today, 0L)) {
            PmDailySnapshot s = baseSnapshot(p, today, 0L);
            fillTaskMetrics(s, leaves);
            s.setStatusCountsJson(statusCountsJson(tasks));
            if (evm != null) {
                s.setPv(evm.pv());
                s.setEv(evm.ev());
                s.setAc(evm.ac());
            }
            s.setProgress(progress);
            s.setHealth(health);
            snapshotRepository.insert(s);
        }
        // active 迭代各一行：燃尽口径（剩余工时/点数/状态/进度），迭代无独立预算故 PV/EV/AC 留空
        LambdaQueryWrapper<PmIteration> iw = new LambdaQueryWrapper<>();
        iw.eq(PmIteration::getProjectId, p.getId()).eq(PmIteration::getStatus, "active");
        for (PmIteration it : iterationRepository.selectList(iw)) {
            if (snapshotExists(p.getId(), today, it.getId())) {
                continue;
            }
            List<PmTask> itTasks = tasks.stream().filter(t -> it.getId().equals(t.getIterationId())).toList();
            PmDailySnapshot s = baseSnapshot(p, today, it.getId());
            fillTaskMetrics(s, leavesOf(itTasks));
            s.setStatusCountsJson(statusCountsJson(itTasks));
            s.setProgress(progressRollup.rollup(itTasks).projectProgress());
            s.setHealth(health);
            snapshotRepository.insert(s);
        }
    }

    private boolean snapshotExists(Long projectId, LocalDate date, Long iterationId) {
        LambdaQueryWrapper<PmDailySnapshot> w = new LambdaQueryWrapper<>();
        w.eq(PmDailySnapshot::getProjectId, projectId)
         .eq(PmDailySnapshot::getSnapshotDate, date)
         .eq(PmDailySnapshot::getIterationId, iterationId);
        return snapshotRepository.selectCount(w) > 0;
    }

    private PmDailySnapshot baseSnapshot(PmProject p, LocalDate today, Long iterationId) {
        PmDailySnapshot s = new PmDailySnapshot();
        s.setProjectId(p.getId());
        s.setSnapshotDate(today);
        s.setIterationId(iterationId);
        s.setTenantId(p.getTenantId());
        s.setCreateBy(JOB_ACTOR);
        s.setCreateTime(LocalDateTime.now());
        return s;
    }

    /** 剩余/总量只计叶子，避免父子重复 */
    private void fillTaskMetrics(PmDailySnapshot s, List<PmTask> leaves) {
        BigDecimal remainingHours = BigDecimal.ZERO;
        BigDecimal totalHours = BigDecimal.ZERO;
        BigDecimal remainingPoints = BigDecimal.ZERO;
        BigDecimal totalPoints = BigDecimal.ZERO;
        for (PmTask t : leaves) {
            BigDecimal est = t.getEstimatedHours() == null ? BigDecimal.ZERO : t.getEstimatedHours();
            BigDecimal rem = t.getRemainingHours() == null ? est : t.getRemainingHours();
            BigDecimal points = t.getStoryPoints() == null ? BigDecimal.ZERO : t.getStoryPoints();
            totalHours = totalHours.add(est);
            // 已完成叶子剩余归零，燃尽才收敛
            boolean finished = "done".equals(t.getStatusCategory()) || "closed".equals(t.getStatusCategory());
            remainingHours = remainingHours.add(finished ? BigDecimal.ZERO : rem);
            totalPoints = totalPoints.add(points);
            remainingPoints = remainingPoints.add(finished ? BigDecimal.ZERO : points);
        }
        s.setRemainingHours(remainingHours.setScale(2, RoundingMode.HALF_UP));
        s.setTotalHours(totalHours.setScale(2, RoundingMode.HALF_UP));
        s.setRemainingPoints(remainingPoints.setScale(1, RoundingMode.HALF_UP));
        s.setTotalPoints(totalPoints.setScale(1, RoundingMode.HALF_UP));
    }

    private String statusCountsJson(List<PmTask> tasks) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("todo", 0);
        counts.put("doing", 0);
        counts.put("done", 0);
        counts.put("closed", 0);
        for (PmTask t : tasks) {
            String category = t.getStatusCategory() == null ? "todo" : t.getStatusCategory();
            counts.computeIfPresent(category, (k, v) -> v + 1);
        }
        try {
            return MAPPER.writeValueAsString(counts);
        } catch (Exception e) {
            log.error("[PmSnapshot] 状态计数序列化失败", e);
            return "{}";
        }
    }

    /** 权重=BAC×叶子估时占比（全 0 等权）；AC=Σ费用记录（含红冲负数）；未设预算返回 null */
    private EvmCalculator.Evm computeEvm(PmProject p, List<PmTask> leaves, LocalDate today) {
        BigDecimal bac = p.getBudgetTotal();
        if (bac == null || bac.compareTo(BigDecimal.ZERO) <= 0 || leaves.isEmpty()) {
            return null;
        }
        BigDecimal ac = BigDecimal.ZERO;
        for (PmCostRecord c : costRecordRepository.selectByProjectId(p.getId())) {
            if (c.getAmount() != null) {
                ac = ac.add(c.getAmount());
            }
        }
        BigDecimal totalEst = BigDecimal.ZERO;
        for (PmTask t : leaves) {
            totalEst = totalEst.add(t.getEstimatedHours() == null ? BigDecimal.ZERO : t.getEstimatedHours());
        }
        List<EvmCalculator.EvmTask> evmTasks = new ArrayList<>();
        for (PmTask t : leaves) {
            BigDecimal weight;
            if (totalEst.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal est = t.getEstimatedHours() == null ? BigDecimal.ZERO : t.getEstimatedHours();
                weight = bac.multiply(est).divide(totalEst, 4, RoundingMode.HALF_UP);
            } else {
                weight = bac.divide(BigDecimal.valueOf(leaves.size()), 4, RoundingMode.HALF_UP);
            }
            // 基线排期优先，未冻结基线的任务退化为计划排期
            LocalDate start = t.getBaselineStart() != null ? t.getBaselineStart() : t.getPlannedStart();
            LocalDate end = t.getBaselineEnd() != null ? t.getBaselineEnd() : t.getPlannedEnd();
            evmTasks.add(new EvmCalculator.EvmTask(weight, t.getProgress() == null ? 0 : t.getProgress(), start, end));
        }
        return evmCalculator.compute(bac, evmTasks, ac, today, false);
    }

    private List<PmTask> leavesOf(List<PmTask> tasks) {
        Set<Long> parentIds = tasks.stream().map(PmTask::getParentId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        return tasks.stream().filter(t -> !parentIds.contains(t.getId())).toList();
    }

    // ===================== ② 08:30 任务到期提醒 =====================

    @Scheduled(cron = "0 30 8 * * ?")
    public void dueReminder() {
        try {
            if (!jobRunner.begin("due-reminder")) {
                return;
            }
            LocalDate today = LocalDate.now();
            LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
            // 只扫 T-3 窗口内及已逾期任务，远期任务不进内存
            w.isNotNull(PmTask::getPlannedEnd).le(PmTask::getPlannedEnd, today.plusDays(3));
            List<PmTask> tasks = taskRepository.selectList(w);
            if (tasks.isEmpty()) {
                return;
            }
            Map<Long, PmProject> projects = activeProjects(tasks.stream().map(PmTask::getProjectId).distinct().toList());
            // 当日提醒一次取回，内存去重（同日同任务同事件跳过），避免逐任务查库
            Set<String> sentToday = todayNotificationKeys("task", List.of("task_due_t3", "task_due_t1", "task_overdue"));
            int sent = 0;
            for (PmTask t : tasks) {
                if (t.getAssigneeId() == null || !projects.containsKey(t.getProjectId())) {
                    continue;
                }
                // statusCategory 可能为 null，SQL notIn 会漏 NULL 行，故内存判定
                if ("done".equals(t.getStatusCategory()) || "closed".equals(t.getStatusCategory())) {
                    continue;
                }
                long days = ChronoUnit.DAYS.between(today, t.getPlannedEnd());
                String event;
                String title;
                String content;
                if (days == 3) {
                    event = "task_due_t3";
                    title = "任务 3 天后到期";
                    content = "「" + t.getTitle() + "」将于 " + t.getPlannedEnd() + " 到期（T-3），请合理安排";
                } else if (days == 1) {
                    event = "task_due_t1";
                    title = "任务明天到期";
                    content = "「" + t.getTitle() + "」将于明天（" + t.getPlannedEnd() + "）到期（T-1），请抓紧收尾";
                } else if (days < 0) {
                    event = "task_overdue";
                    title = "任务已逾期";
                    content = "「" + t.getTitle() + "」已逾期 " + (-days) + " 天（计划 " + t.getPlannedEnd() + "），请尽快处理";
                } else {
                    continue;
                }
                if (sentToday.contains(t.getAssigneeId() + ":" + t.getId() + ":" + event)) {
                    continue;
                }
                noticeSender.send(t.getAssigneeId(), t.getProjectId(), event, title, content, "task", t.getId());
                sent++;
            }
            jobRunner.finish("due-reminder", null);
            log.info("[PmSnapshot] 到期提醒完成：发送 {} 条", sent);
        } catch (Exception e) {
            jobRunner.finish("due-reminder", e);
            log.error("[PmSnapshot] 到期提醒任务失败", e);
        }
    }

    // ===================== ③ 08:40 问题超期升级 =====================

    @Scheduled(cron = "0 40 8 * * ?")
    public void issueEscalation() {
        try {
            if (!jobRunner.begin("issue-escalation")) {
                return;
            }
            LocalDate today = LocalDate.now();
            LambdaQueryWrapper<PmIssue> w = new LambdaQueryWrapper<>();
            w.in(PmIssue::getStatus, List.of("open", "in_progress"))
             .isNotNull(PmIssue::getTargetDate)
             .lt(PmIssue::getTargetDate, today);
            List<PmIssue> issues = issueRepository.selectList(w);
            if (issues.isEmpty()) {
                return;
            }
            Map<Long, PmProject> projects = activeProjects(issues.stream().map(PmIssue::getProjectId).distinct().toList());
            Set<String> sentToday = todayNotificationKeys("issue", List.of("issue_overdue"));
            int escalated = 0;
            for (PmIssue i : issues) {
                PmProject p = projects.get(i.getProjectId());
                if (p == null) {
                    continue;
                }
                // 问题负责人 + 项目负责人去重发送
                Set<Long> receivers = new LinkedHashSet<>();
                if (i.getOwnerId() != null) {
                    receivers.add(i.getOwnerId());
                }
                if (p.getManagerId() != null) {
                    receivers.add(p.getManagerId());
                }
                int sent = 0;
                for (Long receiver : receivers) {
                    if (sentToday.contains(receiver + ":" + i.getId() + ":issue_overdue")) {
                        continue;
                    }
                    noticeSender.send(receiver, i.getProjectId(), "issue_overdue", "问题超期升级",
                            i.getIssueCode() + "「" + i.getTitle() + "」目标日期 " + i.getTargetDate()
                                    + " 已过仍未解决，已自动升级，请尽快处理", "issue", i.getId());
                    sent++;
                }
                if (sent > 0) {
                    activityRecorder.record(i.getProjectId(), "issue", i.getId(), "escalate",
                            List.of(PmActivityRecorder.diff("targetDate", String.valueOf(i.getTargetDate()), "已超期自动升级")));
                    escalated++;
                }
            }
            jobRunner.finish("issue-escalation", null);
            log.info("[PmSnapshot] 问题超期升级完成：{} 个问题", escalated);
        } catch (Exception e) {
            jobRunner.finish("issue-escalation", e);
            log.error("[PmSnapshot] 问题超期升级任务失败", e);
        }
    }

    // ===================== ④ 03:00 回收站 30 天清理 =====================

    @Scheduled(cron = "0 0 3 * * ?")
    public void recycleCleanup() {
        try {
            if (!jobRunner.begin("recycle-cleanup")) {
                return;
            }
            LocalDateTime cutoff = LocalDateTime.now().minusDays(30);
            LambdaQueryWrapper<PmRecycle> w = new LambdaQueryWrapper<>();
            w.lt(PmRecycle::getDeletedAt, cutoff);
            List<PmRecycle> batches = recycleRepository.selectList(w);
            int cleaned = 0;
            for (PmRecycle batch : batches) {
                try {
                    Map<String, List<Long>> cascade = parseCascade(batch.getCascadeJson());
                    // 批次主对象自身必须在清理清单：项目级联 cascade_json 不含 pm_project 本行
                    String ownTable = "project".equals(batch.getTargetType()) ? "pm_project"
                            : "task".equals(batch.getTargetType()) ? "pm_task" : null;
                    if (ownTable != null && batch.getTargetId() != null) {
                        List<Long> ids = cascade.computeIfAbsent(ownTable, k -> new ArrayList<>());
                        if (!ids.contains(batch.getTargetId())) {
                            ids.add(batch.getTargetId());
                        }
                    }
                    for (Map.Entry<String, List<Long>> entry : cascade.entrySet()) {
                        // purgeRows 实现内白名单校验表名，未知表直接抛错落入本批次 catch
                        recycleRepository.purgeRows(entry.getKey(), entry.getValue());
                    }
                    recycleRepository.deleteByIds(List.of(batch.getId()));
                    cleaned++;
                } catch (Exception e) {
                    log.error("[PmSnapshot] 回收站批次清理失败 recycleId={} targetType={}", batch.getId(), batch.getTargetType(), e);
                }
            }
            jobRunner.finish("recycle-cleanup", null);
            log.info("[PmSnapshot] 回收站清理完成：{}/{} 个批次", cleaned, batches.size());
        } catch (Exception e) {
            jobRunner.finish("recycle-cleanup", e);
            log.error("[PmSnapshot] 回收站清理任务失败", e);
        }
    }

    private Map<String, List<Long>> parseCascade(String json) {
        if (json == null || json.isBlank()) {
            return new HashMap<>();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<Map<String, List<Long>>>() {
            });
        } catch (Exception e) {
            // 清单损坏时保留批次不删：删了批次就永久丢失子表 id 线索，留待人工排查
            throw new ServiceException("cascade_json 解析失败：" + e.getMessage());
        }
    }

    // ===================== 公共 =====================

    private Map<Long, PmProject> activeProjects(List<Long> projectIds) {
        if (projectIds.isEmpty()) {
            return Map.of();
        }
        return projectRepository.selectByIds(projectIds).stream()
                .filter(p -> "active".equals(p.getStatus()))
                .collect(Collectors.toMap(PmProject::getId, Function.identity()));
    }

    /** 当日已发通知键集：userId:targetId:eventType（一次查回内存组装，禁 N+1） */
    private Set<String> todayNotificationKeys(String targetType, List<String> eventTypes) {
        LambdaQueryWrapper<PmNotification> w = new LambdaQueryWrapper<>();
        w.eq(PmNotification::getTargetType, targetType)
         .in(PmNotification::getEventType, eventTypes)
         .ge(PmNotification::getCreateTime, LocalDate.now().atStartOfDay());
        Set<String> keys = new HashSet<>();
        for (PmNotification n : notificationRepository.selectList(w)) {
            keys.add(n.getUserId() + ":" + n.getTargetId() + ":" + n.getEventType());
        }
        return keys;
    }
}