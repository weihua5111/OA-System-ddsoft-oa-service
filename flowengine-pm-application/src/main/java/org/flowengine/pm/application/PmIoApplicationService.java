package org.flowengine.pm.application;

import cn.idev.excel.annotation.ExcelProperty;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.excel.utils.ExcelUtil;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmBizSeqAllocator;
import org.flowengine.pm.application.support.PmConfigs;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.repository.PmWorklogRepository;
import org.flowengine.pm.domain.service.LexoRank;
import org.flowengine.pm.domain.service.RiskMatrix;
import org.flowengine.pm.domain.service.WorkflowValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 导入导出应用服务（20261127-chenweihua，契约 05 §26，B12）
 * <p>
 * dry-run 与 import 共用同一套逐行校验：dry-run 0 入库只出报告；import 全过才入库，有错整体拒绝。
 * 任务编号走项目 task_seq 计数器（照 PmTaskApplicationService），状态取工作流初始态；
 * 外部ID幂等：同 project_id+external_id 已存在（库内或文件内先行）即跳过该行。
 * 父编号还原层级：先匹配库内任务编号/外部ID，再匹配文件中先前行外部ID——父先子后，找不到父报行错。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PmIoApplicationService {

    private static final int MAX_LEVEL_DEFAULT = 5;
    private static final BigDecimal HOURS_MAX = new BigDecimal("24");
    private static final BigDecimal DAY_HARD_LIMIT = new BigDecimal("12");
    private static final List<String> PRIORITIES = List.of("P0", "P1", "P2", "P3");
    private static final List<String> WORK_TYPES = List.of("dev", "test", "meeting", "travel", "other");
    private static final List<String> RISK_STRATEGIES = List.of("avoid", "mitigate", "transfer", "accept");
    private static final List<String> DAY_COUNT_STATUSES = List.of("draft", "submitted", "approved");

    private final PmProjectRepository projectRepository;
    private final PmTaskRepository taskRepository;
    private final PmMemberRepository memberRepository;
    private final PmRiskRepository riskRepository;
    private final PmWorklogRepository worklogRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmBizSeqAllocator bizSeq;
    private final WorkflowValidator workflowValidator = new WorkflowValidator();
    private final RiskMatrix riskMatrix = new RiskMatrix();

    // ===================== 模板 =====================

    public void template(String kind, HttpServletResponse response) {
        switch (requireKind(kind)) {
            case "task" -> ExcelUtil.exportExcel(new ArrayList<>(), "任务导入模板", TaskRow.class, response);
            case "risk" -> ExcelUtil.exportExcel(new ArrayList<>(), "风险导入模板", RiskRow.class, response);
            case "worklog" -> ExcelUtil.exportExcel(new ArrayList<>(), "工时导入模板", WorklogRow.class, response);
            default -> throw new ServiceException("kind 只能是 task/risk/worklog");
        }
    }

    // ===================== dry-run / import =====================

    public Map<String, Object> dryRun(String kind, Long projectId, InputStream in) {
        String k = requireKind(kind);
        permission.requireView(projectId);
        PmProject project = permission.requireProject(projectId);
        PmConfigModel config = PmConfigs.parse(project.getConfigJson());
        List<Map<String, Object>> errors = new ArrayList<>();
        int total = switch (k) {
            case "task" -> validateTasks(project, config, ExcelUtil.importExcel(in, TaskRow.class), errors).size();
            case "risk" -> validateRisks(project, config, ExcelUtil.importExcel(in, RiskRow.class), errors).size();
            case "worklog" -> validateWorklogs(project, ExcelUtil.importExcel(in, WorklogRow.class), errors).size();
            default -> throw new ServiceException("kind 只能是 task/risk/worklog");
        };
        return report(total, errors);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importData(String kind, Long projectId, InputStream in) {
        String k = requireKind(kind);
        permission.requireWritable(projectId);
        permission.require(projectId, permFor(k));
        PmProject project = permission.requireProject(projectId);
        PmConfigModel config = PmConfigs.parse(project.getConfigJson());
        List<Map<String, Object>> errors = new ArrayList<>();
        int imported = 0;
        int skipped = 0;
        int total;
        switch (k) {
            case "task" -> {
                List<TaskPlan> plans = validateTasks(project, config, ExcelUtil.importExcel(in, TaskRow.class), errors);
                total = plans.size();
                rejectIfErrors(errors);
                for (TaskPlan plan : plans) {
                    if (plan.duplicate) {
                        skipped++;
                        continue;
                    }
                    insertTask(projectId, config, plan);
                    imported++;
                }
            }
            case "risk" -> {
                List<RiskPlan> plans = validateRisks(project, config, ExcelUtil.importExcel(in, RiskRow.class), errors);
                total = plans.size();
                rejectIfErrors(errors);
                for (RiskPlan plan : plans) {
                    insertRisk(projectId, config, plan);
                    imported++;
                }
            }
            case "worklog" -> {
                List<WorklogPlan> plans = validateWorklogs(project, ExcelUtil.importExcel(in, WorklogRow.class), errors);
                total = plans.size();
                rejectIfErrors(errors);
                for (WorklogPlan plan : plans) {
                    insertWorklog(projectId, plan);
                    imported++;
                }
            }
            default -> throw new ServiceException("kind 只能是 task/risk/worklog");
        }
        activityRecorder.record(projectId, k, projectId, "import",
                List.of(PmActivityRecorder.diff("imported", null, imported)));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("imported", imported);
        out.put("skipped", skipped);
        return out;
    }

    // ===================== export =====================

    public void export(String kind, Long projectId, Map<String, String> params, HttpServletResponse response) {
        String k = requireKind(kind);
        permission.requireView(projectId);
        switch (k) {
            case "task" -> exportTasks(projectId, params, response);
            case "risk" -> exportRisks(projectId, params, response);
            case "worklog" -> exportWorklogs(projectId, params, response);
            default -> throw new ServiceException("kind 只能是 task/risk/worklog");
        }
    }

    private void exportTasks(Long projectId, Map<String, String> p, HttpServletResponse response) {
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.eq(PmTask::getProjectId, projectId);
        w.like(StringUtils.isNotBlank(p.get("title")), PmTask::getTitle, p.get("title"));
        w.eq(StringUtils.isNotBlank(p.get("status")), PmTask::getStatus, p.get("status"));
        w.eq(StringUtils.isNotBlank(p.get("statusCategory")), PmTask::getStatusCategory, p.get("statusCategory"));
        w.eq(StringUtils.isNotBlank(p.get("priority")), PmTask::getPriority, p.get("priority"));
        w.eq(StringUtils.isNotBlank(p.get("itemType")), PmTask::getItemType, p.get("itemType"));
        Long assigneeId = longParam(p.get("assigneeId"));
        Long iterationId = longParam(p.get("iterationId"));
        w.eq(assigneeId != null, PmTask::getAssigneeId, assigneeId);
        w.eq(iterationId != null, PmTask::getIterationId, iterationId);
        String keyword = p.get("keyword");
        if (StringUtils.isNotBlank(keyword)) {
            w.and(k -> k.like(PmTask::getTitle, keyword).or().like(PmTask::getTaskCode, keyword));
        }
        applySecurityFilter(w, projectId);
        w.orderByAsc(PmTask::getRank);
        List<PmTask> tasks = taskRepository.selectList(w);
        // 父编号回显需要全量任务映射（筛选可能把父任务滤掉），一次取回避免逐行查库
        Map<Long, String> codeById = new HashMap<>();
        for (PmTask t : taskRepository.selectByProjectId(projectId)) {
            codeById.put(t.getId(), t.getTaskCode());
        }
        List<TaskExportRow> rows = new ArrayList<>();
        for (PmTask t : tasks) {
            TaskExportRow r = new TaskExportRow();
            r.setTaskCode(t.getTaskCode());
            r.setTitle(t.getTitle());
            r.setParentCode(t.getParentId() == null ? "" : codeById.getOrDefault(t.getParentId(), ""));
            r.setItemType(t.getItemType());
            r.setAssigneeName(t.getAssigneeName());
            r.setPriority(t.getPriority());
            r.setPlannedStart(str(t.getPlannedStart()));
            r.setPlannedEnd(str(t.getPlannedEnd()));
            r.setEstimatedHours(str(t.getEstimatedHours()));
            r.setStoryPoints(str(t.getStoryPoints()));
            r.setExternalId(t.getExternalId());
            r.setStatus(t.getStatus());
            rows.add(r);
        }
        ExcelUtil.exportExcel(rows, "任务", TaskExportRow.class, response);
    }

    private void exportRisks(Long projectId, Map<String, String> p, HttpServletResponse response) {
        LambdaQueryWrapper<PmRisk> w = new LambdaQueryWrapper<>();
        w.eq(PmRisk::getProjectId, projectId);
        w.eq(StringUtils.isNotBlank(p.get("status")), PmRisk::getStatus, p.get("status"));
        w.eq(StringUtils.isNotBlank(p.get("level")), PmRisk::getLevel, p.get("level"));
        w.orderByDesc(PmRisk::getCreateTime);
        List<RiskExportRow> rows = new ArrayList<>();
        for (PmRisk risk : riskRepository.selectList(w)) {
            RiskExportRow r = new RiskExportRow();
            r.setRiskCode(risk.getRiskCode());
            r.setDescription(risk.getDescription());
            r.setCategory(risk.getCategory());
            r.setProbability(str(risk.getProbability()));
            r.setImpact(str(risk.getImpact()));
            r.setScore(str(risk.getScore()));
            r.setLevel(risk.getLevel());
            r.setStrategy(risk.getStrategy());
            r.setOwnerName(risk.getOwnerName());
            r.setStatus(risk.getStatus());
            rows.add(r);
        }
        ExcelUtil.exportExcel(rows, "风险", RiskExportRow.class, response);
    }

    private void exportWorklogs(Long projectId, Map<String, String> p, HttpServletResponse response) {
        Long userId = longParam(p.get("userId"));
        // 与 PmWorklogApplicationService.page 同口径：无审批权限者只能导出本人工时
        if (!permission.hasPerm(projectId, "worklog:approve")) {
            userId = LoginHelper.getUserId();
        }
        LambdaQueryWrapper<PmWorklog> w = new LambdaQueryWrapper<>();
        w.eq(PmWorklog::getProjectId, projectId);
        Long taskId = longParam(p.get("taskId"));
        w.eq(taskId != null, PmWorklog::getTaskId, taskId);
        w.eq(userId != null, PmWorklog::getUserId, userId);
        w.eq(StringUtils.isNotBlank(p.get("status")), PmWorklog::getStatus, p.get("status"));
        LocalDate from = parseDateQuiet(p.get("dateFrom"));
        LocalDate to = parseDateQuiet(p.get("dateTo"));
        w.ge(from != null, PmWorklog::getWorkDate, from);
        w.le(to != null, PmWorklog::getWorkDate, to);
        w.orderByDesc(PmWorklog::getWorkDate).orderByDesc(PmWorklog::getCreateTime);
        Map<Long, String> codeById = new HashMap<>();
        for (PmTask t : taskRepository.selectByProjectId(projectId)) {
            codeById.put(t.getId(), t.getTaskCode());
        }
        List<WorklogExportRow> rows = new ArrayList<>();
        for (PmWorklog log : worklogRepository.selectList(w)) {
            WorklogExportRow r = new WorklogExportRow();
            r.setTaskCode(codeById.getOrDefault(log.getTaskId(), ""));
            r.setWorkDate(str(log.getWorkDate()));
            r.setHours(str(log.getHours()));
            r.setWorkType(log.getWorkType());
            r.setRemark(log.getRemark());
            r.setUserName(log.getUserName());
            r.setStatus(log.getStatus());
            rows.add(r);
        }
        ExcelUtil.exportExcel(rows, "工时", WorklogExportRow.class, response);
    }

    // ===================== 校验 =====================

    private List<TaskPlan> validateTasks(PmProject project, PmConfigModel config, List<TaskRow> rows,
                                         List<Map<String, Object>> errors) {
        Long projectId = project.getId();
        Map<String, Long> memberByName = memberByName(projectId);
        Map<String, PmTask> byCode = new HashMap<>();
        Map<String, PmTask> byExternalId = new HashMap<>();
        for (PmTask t : taskRepository.selectByProjectId(projectId)) {
            byCode.put(t.getTaskCode(), t);
            if (StringUtils.isNotBlank(t.getExternalId())) {
                byExternalId.put(t.getExternalId(), t);
            }
        }
        List<TaskPlan> plans = new ArrayList<>();
        Map<String, TaskPlan> priorByExternalId = new HashMap<>();
        Set<String> seenExternalIds = new HashSet<>(byExternalId.keySet());
        for (int i = 0; i < rows.size(); i++) {
            TaskRow row = rows.get(i);
            int rowNum = i + 2;
            TaskPlan plan = new TaskPlan(row, rowNum);
            if (StringUtils.isBlank(row.getTitle())) {
                addError(errors, rowNum, "标题", "标题不能为空");
            } else if (row.getTitle().trim().length() > 300) {
                addError(errors, rowNum, "标题", "标题最多 300 字");
            }
            plan.itemType = StringUtils.isBlank(row.getItemType()) ? "task" : row.getItemType().trim();
            if (config.getItemTypes() == null || config.getItemTypes().stream().noneMatch(t -> t.getKey().equals(plan.itemType))) {
                addError(errors, rowNum, "类型", "项目未配置工作项类型：" + plan.itemType);
            }
            plan.priority = StringUtils.isBlank(row.getPriority()) ? "P2" : row.getPriority().trim();
            if (!PRIORITIES.contains(plan.priority)) {
                addError(errors, rowNum, "优先级", "优先级只能是 P0/P1/P2/P3");
            }
            plan.plannedStart = parseDateField(row.getPlannedStart(), rowNum, "计划开始", errors);
            plan.plannedEnd = parseDateField(row.getPlannedEnd(), rowNum, "计划结束", errors);
            if (plan.plannedStart != null && plan.plannedEnd != null && plan.plannedEnd.isBefore(plan.plannedStart)) {
                addError(errors, rowNum, "计划结束", "计划结束日期不能早于开始日期");
            }
            plan.estimatedHours = decimalField(row.getEstimatedHours(), rowNum, "预估工时", errors);
            plan.storyPoints = decimalField(row.getStoryPoints(), rowNum, "故事点", errors);
            if (StringUtils.isNotBlank(row.getAssigneeName())) {
                String name = row.getAssigneeName().trim();
                plan.assigneeId = memberByName.get(name);
                if (plan.assigneeId == null) {
                    addError(errors, rowNum, "负责人姓名", "不是本项目成员：" + name);
                }
            }
            String externalId = trimToNull(row.getExternalId());
            if (externalId != null) {
                if (!seenExternalIds.add(externalId)) {
                    // 幂等：库内或文件内先行同外部ID → 入库时跳过，不算行错
                    plan.duplicate = true;
                } else {
                    priorByExternalId.put(externalId, plan);
                }
            }
            String parentCode = trimToNull(row.getParentCode());
            if (parentCode != null) {
                PmTask existing = byCode.get(parentCode);
                if (existing == null) {
                    existing = byExternalId.get(parentCode);
                }
                if (existing != null) {
                    plan.existingParent = existing;
                } else {
                    plan.parentPlan = priorByExternalId.get(parentCode);
                    if (plan.parentPlan == null) {
                        addError(errors, rowNum, "父编号", "父编号不存在：" + parentCode
                                + "（须为已有任务编号/外部ID，或文件中先前行填写的外部ID）");
                    }
                }
            }
            int level = levelOf(plan);
            int maxLevel = config.getItemTypes() == null ? MAX_LEVEL_DEFAULT
                    : config.getItemTypes().stream().filter(t -> t.getKey().equals(plan.itemType))
                    .map(PmConfigModel.ItemType::getMaxLevel).filter(Objects::nonNull).findFirst().orElse(MAX_LEVEL_DEFAULT);
            if (level > maxLevel) {
                addError(errors, rowNum, "父编号", "任务层级超过上限 " + maxLevel);
            }
            plans.add(plan);
        }
        return plans;
    }

    private int levelOf(TaskPlan plan) {
        if (plan.existingParent != null) {
            return (plan.existingParent.getLevel() == null ? 1 : plan.existingParent.getLevel()) + 1;
        }
        if (plan.parentPlan != null) {
            return levelOf(plan.parentPlan) + 1;
        }
        return 1;
    }

    private List<RiskPlan> validateRisks(PmProject project, PmConfigModel config, List<RiskRow> rows,
                                         List<Map<String, Object>> errors) {
        Map<String, Long> memberByName = memberByName(project.getId());
        PmConfigModel.RiskThresholds thresholds = config.getRiskThresholds();
        Integer red = thresholds == null ? null : thresholds.getRed();
        Integer yellow = thresholds == null ? null : thresholds.getYellow();
        List<RiskPlan> plans = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            RiskRow row = rows.get(i);
            int rowNum = i + 2;
            RiskPlan plan = new RiskPlan(row, rowNum);
            if (StringUtils.isBlank(row.getDescription())) {
                addError(errors, rowNum, "描述", "风险描述不能为空");
            }
            plan.probability = intField(row.getProbability(), rowNum, "概率", errors);
            plan.impact = intField(row.getImpact(), rowNum, "影响", errors);
            if (plan.probability != null && (plan.probability < 1 || plan.probability > 5)) {
                addError(errors, rowNum, "概率", "概率取值范围为 1–5");
                plan.probability = null;
            }
            if (plan.impact != null && (plan.impact < 1 || plan.impact > 5)) {
                addError(errors, rowNum, "影响", "影响取值范围为 1–5");
                plan.impact = null;
            }
            plan.strategy = StringUtils.isBlank(row.getStrategy()) ? "mitigate" : row.getStrategy().trim();
            if (!RISK_STRATEGIES.contains(plan.strategy)) {
                addError(errors, rowNum, "应对策略", "应对策略只能是 avoid/mitigate/transfer/accept");
            }
            if (StringUtils.isNotBlank(row.getOwnerName())) {
                String name = row.getOwnerName().trim();
                plan.ownerId = memberByName.get(name);
                if (plan.ownerId == null) {
                    addError(errors, rowNum, "责任人姓名", "不是本项目成员：" + name);
                } else {
                    plan.ownerName = name;
                }
            }
            if (plan.probability != null && plan.impact != null) {
                RiskMatrix.Scored scored = riskMatrix.score(plan.probability, plan.impact, red, yellow);
                plan.score = scored.score();
                plan.level = scored.level();
                if ("red".equals(scored.level())) {
                    // 与 PmRiskApplicationService.insert 同门禁：红色风险强制挂应对任务，模板无此列只能在系统内创建
                    addError(errors, rowNum, "概率", "红色风险必须指定应对任务，请在系统内创建该风险");
                }
            }
            plans.add(plan);
        }
        return plans;
    }

    private List<WorklogPlan> validateWorklogs(PmProject project, List<WorklogRow> rows,
                                               List<Map<String, Object>> errors) {
        Map<String, PmTask> byCode = new HashMap<>();
        for (PmTask t : taskRepository.selectByProjectId(project.getId())) {
            byCode.put(t.getTaskCode(), t);
        }
        Long me = LoginHelper.getUserId();
        Map<LocalDate, BigDecimal> dayTotals = new HashMap<>();
        List<WorklogPlan> plans = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            WorklogRow row = rows.get(i);
            int rowNum = i + 2;
            WorklogPlan plan = new WorklogPlan(row, rowNum);
            String taskCode = trimToNull(row.getTaskCode());
            if (taskCode == null) {
                addError(errors, rowNum, "任务编号", "任务编号不能为空");
            } else {
                plan.task = byCode.get(taskCode);
                if (plan.task == null) {
                    addError(errors, rowNum, "任务编号", "任务编号不存在：" + taskCode);
                }
            }
            plan.workDate = parseDateField(row.getWorkDate(), rowNum, "日期", errors);
            if (plan.workDate != null && plan.workDate.isAfter(LocalDate.now())) {
                addError(errors, rowNum, "日期", "工作日期不能是未来日期");
            }
            plan.hours = decimalField(row.getHours(), rowNum, "小时", errors);
            if (plan.hours != null) {
                if (plan.hours.signum() <= 0) {
                    addError(errors, rowNum, "小时", "工时必须大于 0");
                } else if (plan.hours.compareTo(HOURS_MAX) > 0) {
                    addError(errors, rowNum, "小时", "单条工时不能超过 24 小时");
                }
            }
            plan.workType = StringUtils.isBlank(row.getWorkType()) ? "dev" : row.getWorkType().trim();
            if (!WORK_TYPES.contains(plan.workType)) {
                addError(errors, rowNum, "工作类型", "工作类型只能是 dev/test/meeting/travel/other");
            }
            // 同人同日 12h 硬限：库内合计 + 文件内累计一起算（照 PmWorklogApplicationService.create）
            if (plan.workDate != null && plan.hours != null && plan.hours.signum() > 0) {
                BigDecimal base = dayTotals.computeIfAbsent(plan.workDate, d -> sumDayHours(me, d));
                BigDecimal total = base.add(plan.hours);
                if (total.compareTo(DAY_HARD_LIMIT) > 0) {
                    addError(errors, rowNum, "小时", "当日工时合计 " + total.stripTrailingZeros().toPlainString()
                            + "h，超过 12 小时硬限");
                } else {
                    dayTotals.put(plan.workDate, total);
                }
            }
            plans.add(plan);
        }
        return plans;
    }

    // ===================== 入库 =====================

    private void insertTask(Long projectId, PmConfigModel config, TaskPlan plan) {
        Long parentId = null;
        String parentPath = "/";
        int level = 1;
        if (plan.existingParent != null) {
            parentId = plan.existingParent.getId();
            parentPath = plan.existingParent.getPath() == null ? "/" : plan.existingParent.getPath();
            level = (plan.existingParent.getLevel() == null ? 1 : plan.existingParent.getLevel()) + 1;
        } else if (plan.parentPlan != null) {
            if (plan.parentPlan.created == null) {
                throw new ServiceException("第 " + plan.rowNum + " 行的父任务行未成功入库，无法还原层级");
            }
            PmTask parent = plan.parentPlan.created;
            parentId = parent.getId();
            parentPath = parent.getPath();
            level = (parent.getLevel() == null ? 1 : parent.getLevel()) + 1;
        }
        // 编号：项目计数器自增（乐观锁兜底并发），逐行取最新版本
        PmProject project = permission.requireProject(projectId);
        PmProject counter = new PmProject();
        counter.setId(projectId);
        counter.setTaskSeq((project.getTaskSeq() == null ? 0 : project.getTaskSeq()) + 1);
        counter.setUpdateBy(LoginHelper.getUserIdStr());
        counter.setUpdateTime(LocalDateTime.now());
        if (projectRepository.updateWithVersion(counter, project.getVersion()) == 0) {
            throw new ServiceException("项目已被其他人修改，请重试", 409);
        }
        int taskNo = counter.getTaskSeq();
        PmTask t = new PmTask();
        t.setProjectId(projectId);
        t.setTaskNo(taskNo);
        t.setTaskCode(project.getProjectKey() + "-" + taskNo);
        t.setTitle(plan.row.getTitle().trim());
        t.setItemType(plan.itemType);
        t.setParentId(parentId);
        t.setLevel(level);
        t.setPath(parentPath);
        t.setSortNo(taskNo);
        PmConfigModel.Status initial = workflowValidator.initialStatus(config, plan.itemType);
        t.setStatus(initial.getKey());
        t.setStatusCategory(initial.getCategory());
        t.setPriority(plan.priority);
        t.setAssigneeId(plan.assigneeId);
        t.setAssigneeName(plan.assigneeId == null ? null : trimToNull(plan.row.getAssigneeName()));
        t.setCreatorId(LoginHelper.getUserId());
        t.setCreatorName(LoginHelper.getNickName());
        t.setPlannedStart(plan.plannedStart);
        t.setPlannedEnd(plan.plannedEnd);
        t.setEstimatedHours(plan.estimatedHours == null ? BigDecimal.ZERO : plan.estimatedHours);
        t.setRemainingHours(t.getEstimatedHours());
        t.setConsumedHours(BigDecimal.ZERO);
        t.setStoryPoints(plan.storyPoints);
        t.setProgress(0);
        t.setDurationDays(durationDays(plan.plannedStart, plan.plannedEnd));
        t.setIsMilestone("0");
        t.setConstraintType("asap");
        t.setChangeFreeze("0");
        t.setExternalId(trimToNull(plan.row.getExternalId()));
        t.setRank(nextRank(projectId, parentId));
        t.setVersion(0);
        t.setTenantId(LoginHelper.getTenantId());
        t.setCreateBy(LoginHelper.getUserIdStr());
        t.setCreateTime(LocalDateTime.now());
        t.setDelFlag("0");
        taskRepository.insert(t);
        // path 补自身 id（照 PmTaskApplicationService.create）
        PmTask pathPatch = new PmTask();
        pathPatch.setId(t.getId());
        pathPatch.setPath(parentPath + t.getId() + "/");
        taskRepository.updateWithVersion(pathPatch, null);
        t.setPath(pathPatch.getPath());
        plan.created = t;
    }

    private void insertRisk(Long projectId, PmConfigModel config, RiskPlan plan) {
        PmRisk risk = new PmRisk();
        risk.setProjectId(projectId);
        risk.setRiskCode(bizSeq.nextCode(projectId, PmBizSeqAllocator.Kind.RISK));
        risk.setDescription(plan.row.getDescription().trim());
        risk.setCategory(trimToNull(plan.row.getCategory()));
        risk.setProbability(plan.probability);
        risk.setImpact(plan.impact);
        risk.setScore(plan.score);
        risk.setLevel(plan.level);
        risk.setStrategy(plan.strategy);
        risk.setOwnerId(plan.ownerId == null ? LoginHelper.getUserId() : plan.ownerId);
        risk.setOwnerName(plan.ownerName == null ? LoginHelper.getNickName() : plan.ownerName);
        risk.setStatus("open");
        risk.setVersion(0);
        risk.setTenantId(LoginHelper.getTenantId());
        risk.setCreateBy(LoginHelper.getUserIdStr());
        risk.setCreateTime(LocalDateTime.now());
        risk.setDelFlag("0");
        riskRepository.insert(risk);
    }

    private void insertWorklog(Long projectId, WorklogPlan plan) {
        PmWorklog entity = new PmWorklog();
        entity.setProjectId(projectId);
        entity.setTaskId(plan.task.getId());
        entity.setUserId(LoginHelper.getUserId());
        entity.setUserName(LoginHelper.getNickName());
        entity.setWorkDate(plan.workDate);
        entity.setHours(plan.hours);
        entity.setWorkType(plan.workType);
        entity.setRemark(trimToNull(plan.row.getRemark()));
        entity.setStatus("draft");
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        worklogRepository.insert(entity);
        adjustTaskHours(plan.task.getId(), plan.hours);
    }

    /** 任务 consumed/remaining 联动（照 PmWorklogApplicationService.adjustTaskHours，乐观锁重试一次） */
    private void adjustTaskHours(Long taskId, BigDecimal delta) {
        for (int attempt = 0; attempt < 2; attempt++) {
            PmTask task = taskRepository.selectById(taskId);
            if (task == null) {
                throw new ServiceException("任务不存在或已被删除");
            }
            PmTask patch = new PmTask();
            patch.setId(taskId);
            BigDecimal consumed = task.getConsumedHours() == null ? BigDecimal.ZERO : task.getConsumedHours();
            patch.setConsumedHours(consumed.add(delta).max(BigDecimal.ZERO));
            if (task.getRemainingHours() != null) {
                patch.setRemainingHours(task.getRemainingHours().subtract(delta).max(BigDecimal.ZERO));
            }
            patch.setUpdateBy(LoginHelper.getUserIdStr());
            patch.setUpdateTime(LocalDateTime.now());
            if (taskRepository.updateWithVersion(patch, task.getVersion()) > 0) {
                return;
            }
        }
        throw new ServiceException("任务已被其他人修改，请刷新后重试", 409);
    }

    // ===================== 私有工具 =====================

    /** 安全角色任务过滤（照 PmTaskApplicationService.applySecurityFilter，跨簇不共享私有方法故自持一份） */
    private void applySecurityFilter(LambdaQueryWrapper<PmTask> w, Long projectId) {
        if (permission.isSuperAdmin()) {
            return;
        }
        String role = permission.roleOf(projectId);
        if ("owner".equals(role) || "admin".equals(role)) {
            return;
        }
        if (role == null) {
            w.isNull(PmTask::getSecurityRole);
            return;
        }
        w.and(s -> s.isNull(PmTask::getSecurityRole).or().eq(PmTask::getSecurityRole, role));
    }

    private String nextRank(Long projectId, Long parentId) {
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.eq(PmTask::getProjectId, projectId);
        if (parentId == null) {
            w.isNull(PmTask::getParentId);
        } else {
            w.eq(PmTask::getParentId, parentId);
        }
        w.orderByDesc(PmTask::getRank).last("LIMIT 1");
        List<PmTask> last = taskRepository.selectList(w);
        return last.isEmpty() ? LexoRank.initial(0) : LexoRank.between(last.get(0).getRank(), null);
    }

    private Map<String, Long> memberByName(Long projectId) {
        Map<String, Long> out = new HashMap<>();
        for (PmMember m : memberRepository.selectByProjectId(projectId)) {
            if (m.getUserName() != null) {
                out.putIfAbsent(m.getUserName(), m.getUserId());
            }
        }
        return out;
    }

    private BigDecimal sumDayHours(Long userId, LocalDate workDate) {
        LambdaQueryWrapper<PmWorklog> w = new LambdaQueryWrapper<>();
        w.select(PmWorklog::getHours);
        w.eq(PmWorklog::getUserId, userId).eq(PmWorklog::getWorkDate, workDate);
        w.in(PmWorklog::getStatus, DAY_COUNT_STATUSES);
        return worklogRepository.selectList(w).stream()
                .map(PmWorklog::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private int durationDays(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return 1;
        }
        return (int) Math.max(ChronoUnit.DAYS.between(start, end) + 1, 1);
    }

    private String requireKind(String kind) {
        String k = kind == null ? "" : kind.trim();
        if (!List.of("task", "risk", "worklog").contains(k)) {
            throw new ServiceException("kind 只能是 task/risk/worklog");
        }
        return k;
    }

    private String permFor(String kind) {
        return switch (kind) {
            case "task" -> "task:create";
            case "risk" -> "risk:create";
            case "worklog" -> "worklog:add";
            default -> throw new ServiceException("kind 只能是 task/risk/worklog");
        };
    }

    private void rejectIfErrors(List<Map<String, Object>> errors) {
        if (!errors.isEmpty()) {
            Map<String, Object> first = errors.get(0);
            throw new ServiceException("导入校验未通过，共 " + errors.size() + " 处错误，已整体拒绝入库（首条：第 "
                    + first.get("row") + " 行 " + first.get("field") + " " + first.get("message") + "）");
        }
    }

    private Map<String, Object> report(int total, List<Map<String, Object>> errors) {
        long errorRows = errors.stream().map(e -> e.get("row")).distinct().count();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("errors", errors);
        out.put("validRows", total - (int) errorRows);
        return out;
    }

    private void addError(List<Map<String, Object>> errors, int row, String field, String message) {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("row", row);
        e.put("field", field);
        e.put("message", message);
        errors.add(e);
    }

    private LocalDate parseDateField(String s, int rowNum, String field, List<Map<String, Object>> errors) {
        if (StringUtils.isBlank(s)) {
            return null;
        }
        try {
            return LocalDate.parse(s.trim());
        } catch (DateTimeParseException e) {
            addError(errors, rowNum, field, "日期格式应为 yyyy-MM-dd：" + s);
            return null;
        }
    }

    private LocalDate parseDateQuiet(String s) {
        if (StringUtils.isBlank(s)) {
            return null;
        }
        try {
            return LocalDate.parse(s.trim());
        } catch (DateTimeParseException e) {
            throw new ServiceException("日期格式应为 yyyy-MM-dd：" + s);
        }
    }

    private BigDecimal decimalField(String s, int rowNum, String field, List<Map<String, Object>> errors) {
        if (StringUtils.isBlank(s)) {
            return null;
        }
        try {
            BigDecimal v = new BigDecimal(s.trim());
            if (v.signum() < 0) {
                addError(errors, rowNum, field, "不能为负数：" + s);
                return null;
            }
            return v;
        } catch (NumberFormatException e) {
            addError(errors, rowNum, field, "必须是数字：" + s);
            return null;
        }
    }

    private Integer intField(String s, int rowNum, String field, List<Map<String, Object>> errors) {
        if (StringUtils.isBlank(s)) {
            addError(errors, rowNum, field, "不能为空");
            return null;
        }
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            addError(errors, rowNum, field, "必须是整数：" + s);
            return null;
        }
    }

    private Long longParam(String s) {
        if (StringUtils.isBlank(s)) {
            return null;
        }
        try {
            return Long.valueOf(s.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("ID格式错误：" + s);
        }
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    // ===================== 校验计划 / Excel 行 =====================

    private static class TaskPlan {
        final TaskRow row;
        final int rowNum;
        String itemType;
        String priority;
        Long assigneeId;
        LocalDate plannedStart;
        LocalDate plannedEnd;
        BigDecimal estimatedHours;
        BigDecimal storyPoints;
        PmTask existingParent;
        TaskPlan parentPlan;
        boolean duplicate;
        PmTask created;

        TaskPlan(TaskRow row, int rowNum) {
            this.row = row;
            this.rowNum = rowNum;
        }
    }

    private static class RiskPlan {
        final RiskRow row;
        final int rowNum;
        Integer probability;
        Integer impact;
        Integer score;
        String level;
        String strategy;
        Long ownerId;
        String ownerName;

        RiskPlan(RiskRow row, int rowNum) {
            this.row = row;
            this.rowNum = rowNum;
        }
    }

    private static class WorklogPlan {
        final WorklogRow row;
        final int rowNum;
        PmTask task;
        LocalDate workDate;
        BigDecimal hours;
        String workType;

        WorklogPlan(WorklogRow row, int rowNum) {
            this.row = row;
            this.rowNum = rowNum;
        }
    }

    /** 导入行全 String 接收：类型转换失败要落到行级报告而不是整体抛异常；导入禁用链式 setter */
    @Data
    public static class TaskRow {
        @ExcelProperty("标题")
        private String title;
        @ExcelProperty("父编号")
        private String parentCode;
        @ExcelProperty("类型")
        private String itemType;
        @ExcelProperty("负责人姓名")
        private String assigneeName;
        @ExcelProperty("优先级")
        private String priority;
        @ExcelProperty("计划开始")
        private String plannedStart;
        @ExcelProperty("计划结束")
        private String plannedEnd;
        @ExcelProperty("预估工时")
        private String estimatedHours;
        @ExcelProperty("故事点")
        private String storyPoints;
        @ExcelProperty("外部ID")
        private String externalId;
    }

    @Data
    public static class RiskRow {
        @ExcelProperty("描述")
        private String description;
        @ExcelProperty("分类")
        private String category;
        @ExcelProperty("概率")
        private String probability;
        @ExcelProperty("影响")
        private String impact;
        @ExcelProperty("应对策略")
        private String strategy;
        @ExcelProperty("责任人姓名")
        private String ownerName;
    }

    @Data
    public static class WorklogRow {
        @ExcelProperty("任务编号")
        private String taskCode;
        @ExcelProperty("日期")
        private String workDate;
        @ExcelProperty("小时")
        private String hours;
        @ExcelProperty("工作类型")
        private String workType;
        @ExcelProperty("备注")
        private String remark;
    }

    @Data
    public static class TaskExportRow {
        @ExcelProperty("任务编号")
        private String taskCode;
        @ExcelProperty("标题")
        private String title;
        @ExcelProperty("父编号")
        private String parentCode;
        @ExcelProperty("类型")
        private String itemType;
        @ExcelProperty("负责人姓名")
        private String assigneeName;
        @ExcelProperty("优先级")
        private String priority;
        @ExcelProperty("计划开始")
        private String plannedStart;
        @ExcelProperty("计划结束")
        private String plannedEnd;
        @ExcelProperty("预估工时")
        private String estimatedHours;
        @ExcelProperty("故事点")
        private String storyPoints;
        @ExcelProperty("外部ID")
        private String externalId;
        @ExcelProperty("状态")
        private String status;
    }

    @Data
    public static class RiskExportRow {
        @ExcelProperty("风险编号")
        private String riskCode;
        @ExcelProperty("描述")
        private String description;
        @ExcelProperty("分类")
        private String category;
        @ExcelProperty("概率")
        private String probability;
        @ExcelProperty("影响")
        private String impact;
        @ExcelProperty("分值")
        private String score;
        @ExcelProperty("等级")
        private String level;
        @ExcelProperty("应对策略")
        private String strategy;
        @ExcelProperty("责任人姓名")
        private String ownerName;
        @ExcelProperty("状态")
        private String status;
    }

    @Data
    public static class WorklogExportRow {
        @ExcelProperty("任务编号")
        private String taskCode;
        @ExcelProperty("日期")
        private String workDate;
        @ExcelProperty("小时")
        private String hours;
        @ExcelProperty("工作类型")
        private String workType;
        @ExcelProperty("备注")
        private String remark;
        @ExcelProperty("记录人")
        private String userName;
        @ExcelProperty("状态")
        private String status;
    }
}