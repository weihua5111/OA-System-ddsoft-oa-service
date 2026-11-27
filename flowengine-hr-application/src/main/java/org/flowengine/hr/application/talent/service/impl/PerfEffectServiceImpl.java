package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.query.HrChangeLogQuery;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrMasks;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.core.support.HrSalaries;
import org.flowengine.hr.application.talent.cmd.HrPerfCalibrateCmd;
import org.flowengine.hr.application.talent.cmd.HrPerfPlanCmd;
import org.flowengine.hr.application.talent.service.PerfEffectService;
import org.flowengine.hr.application.talent.support.TalentRules;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrRewardPunishmentRepository;
import org.flowengine.hr.domain.core.repository.HrSalaryHistoryRepository;
import org.flowengine.hr.domain.talent.entity.HrPerfPlan;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;
import org.flowengine.hr.domain.talent.repository.HrPerfPlanRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 绩效结果联动服务实现（前端 talent-effects.ts confirmPerf + calibration.vue 同语义，
 * 单事务原子写入：前置校验全部先于写入，冲突/失败零写入）。
 * 20261117-chenweihua：
 * - confirm：calibrated→confirmed + grade 限方案等级集 + perfCoefficientOf 系数（TalentRules
 *   单一出口，行自身 grade 求值不读投影）；confirmed 幂等短路零写入。
 * - 员工绩效投影挂点（perfGrade/perfCoefficient/perfPeriod + 周期单调守卫）：hr_employee/extension
 *   无投影列（schema 冻结不臆造字段），档案时间线以 changeLog entity=employee 承载；
 *   B4 门户 my-performance 与 P2 核算按 confirmed 任务聚合消费系数（perfCoefficientOf 供 B2 调薪参考）。
 * - 调薪建议（suggestRaise 逐字）：连续优秀=同方案同人确认周期序（period 字符串倒序，未确认周期
 *   不作断档）自当前周期连续 ≥2 期 S/A；基数=最新定薪沿革（排除 sourceDoc='绩效建议'，
 *   HrSalaries.latestSalary 同口径——建议行非定薪真源，防连续周期建议复利）；无定薪沿革不臆造基数；
 *   建议=基数×1.1 四舍五入到元，effectDate=建议登记日（生效日由调薪单据决定）；
 *   幂等键=留痕 field='调薪建议' sourceDoc=任务 id（状态被外部重置后重复确认不重复生成建议）；
 *   建议行 sourceDoc='绩效建议' 已被 B2 latestSalaryOf 排除口径（定薪真源不受建议污染）。
 * - 留痕薪资金段一律 HrMasks.salary（R49 写入侧）；出参建议金额按 SALARY_VIEW 门控
 *   （calibration.vue R49 展示侧：持 CALIBRATE/EDIT 未必持 SALARY_VIEW）。
 * - calibrate：分布对照是警示不阻断（calibration.vue overGrades 仅 NAlert 警示，saveCalibrate
 *   无分布硬门——后端联动口径与前端演示意图一致）；终态冻结照 T4-R1 Important-2。
 * - 审批预留（Flowable 挂点照 B0）：PERF 域无 APPROVE 码（前端 Task 3 冻结），确认即终态，
 *   hr:perf:calibrate 直接确认路径（R1 裁决对齐 calibration.vue confirmResult）；
 *   Flowable 接通后由回调驱动 confirm，本服务不引 Flowable 依赖。
 */
@Service("perfEffectService")
@RequiredArgsConstructor
public class PerfEffectServiceImpl implements PerfEffectService {

    private final HrPerfTaskRepository perfTaskRepository;
    private final HrPerfPlanRepository perfPlanRepository;
    private final HrSalaryHistoryRepository salaryHistoryRepository;
    private final HrRewardPunishmentRepository rewardPunishmentRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;
    private final HrChangeLogService changeLogService;
    private final HrPermissionGate permissionGate;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String STATUS_MANAGER_DONE = "managerDone";
    private static final String STATUS_CALIBRATED = "calibrated";
    private static final String STATUS_CONFIRMED = "confirmed";
    private static final String FREEZE_MSG = "绩效任务已校准/确认，不可编辑";
    /** 连续优秀等级集（talent-effects.ts L180 EXCELLENT_GRADES） */
    private static final Set<String> EXCELLENT_GRADES = Set.of("S", "A");
    /** 调薪建议上浮率（talent-effects.ts L181 RAISE_RATE=1.1，四舍五入到元） */
    private static final BigDecimal RAISE_RATE = new BigDecimal("1.1");
    private static final String FIELD_SUGGESTION = "调薪建议";
    private static final String KIND_PUNISHMENT = "punishment";
    private static final String DOC_EFFECTED = "effected";

    /** 校准待落位行（校验遍捕获前值，落位遍留痕用——grade 在校验遍已置新值供分布对照） */
    private record PendingCalibrate(HrPerfTask task, String beforeGrade) {
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConfirmResult confirm(Long taskId) {
        HrPerfTask task = requireTask(taskId);
        // 幂等短路最先（前端同口径）：confirmed 复用返回零写入
        if (STATUS_CONFIRMED.equals(task.getStatus())) {
            return new ConfirmResult("结果已确认，复用既有联动", TalentRules.perfCoefficientOf(task.getGrade()), null, null);
        }
        if (!STATUS_CALIBRATED.equals(task.getStatus())) {
            throw new ServiceException("仅待确认任务可确认");
        }
        HrPerfPlan plan = perfPlanRepository.selectById(task.getPlanId());
        if (plan == null) {
            throw new ServiceException("考核方案不存在，无法确认");
        }
        List<TalentRules.GradeRatio> ratios = parseRatios(plan.getGradeRatios());
        if (StringUtils.isBlank(task.getGrade()) || ratios.stream().noneMatch(r -> task.getGrade().equals(r.grade()))) {
            throw new ServiceException("绩效等级无效，不可确认");
        }
        HrEmployeeView emp = employeeProjectionRepository.selectEmployeeByUserId(task.getUserId());
        if (emp == null) {
            throw new ServiceException("员工不存在，无法联动档案");
        }
        BigDecimal coefficient = TalentRules.perfCoefficientOf(task.getGrade());
        task.setStatus(STATUS_CONFIRMED);
        task.setUpdateBy(HrAudit.userIdStr());
        task.setUpdateTime(LocalDateTime.now());
        if (perfTaskRepository.updateById(task) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 员工绩效投影挂点：无投影列不写员工本体（见类头），档案时间线经 changeLog 承载；
        // 周期单调守卫由消费侧（B4 门户/P2 核算）按 confirmed 任务最新周期聚合天然满足
        String empName = StringUtils.isNotBlank(emp.getNickName()) ? emp.getNickName() : String.valueOf(task.getUserId());
        appendLog("perfTask", task.getId(), empName + " " + task.getPeriod() + " 考核任务", "结果确认",
                "待确认", task.getGrade() + "/已确认（审批预留）/系数" + plain(coefficient), task.getId());
        appendLog("employee", task.getUserId(), empName, "绩效确认",
                "", task.getPeriod() + "/" + task.getGrade() + "/系数" + plain(coefficient), task.getId());
        Suggestion suggestion = suggestRaise(task, empName);
        return new ConfirmResult(
                "已确认 " + empName + " " + task.getPeriod() + " 绩效结果（系数 " + plain(coefficient) + "）",
                coefficient, suggestion, punishmentTipOf(task.getUserId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CalibrateResult calibrate(Long planId, HrPerfCalibrateCmd cmd) {
        if (planId == null) {
            throw new ServiceException("考核方案 id 不能为空");
        }
        HrPerfPlan plan = perfPlanRepository.selectById(planId);
        if (plan == null) {
            throw new ServiceException("考核方案不存在");
        }
        String period = cmd == null || cmd.getPeriod() == null ? "" : cmd.getPeriod().trim();
        if (period.isEmpty()) {
            throw new ServiceException("考核周期必填");
        }
        List<TalentRules.GradeRatio> ratios = parseRatios(plan.getGradeRatios());
        // 范围任务：方案×周期（calibration.vue scopeTasks 口径；部门收窄是前端展示过滤，
        // 分布对照以全周期编制为基数——未评任务也占基数，暴露「评完即超」风险）
        List<HrPerfTask> tasks = new ArrayList<>();
        for (HrPerfTask t : perfTaskRepository.selectByPlanId(planId)) {
            if (period.equals(t.getPeriod())) {
                tasks.add(t);
            }
        }
        if (tasks.isEmpty()) {
            throw new ServiceException("当前范围无考核任务");
        }
        List<HrPerfCalibrateCmd.Adjustment> adjustments =
                cmd.getAdjustments() == null ? List.of() : cmd.getAdjustments();
        // 两遍处理：先全量校验（任一非法整批拒绝零写入，单事务原子），再批量落位
        List<PendingCalibrate> toApply = new ArrayList<>();
        for (HrPerfCalibrateCmd.Adjustment adj : adjustments) {
            if (adj == null || adj.getTaskId() == null) {
                throw new ServiceException("校准任务 id 不能为空");
            }
            HrPerfTask task = tasks.stream().filter(t -> adj.getTaskId().equals(t.getId())).findFirst().orElse(null);
            if (task == null) {
                throw new ServiceException("任务不属于该方案周期");
            }
            if (StringUtils.isBlank(adj.getGrade()) || ratios.stream().noneMatch(r -> adj.getGrade().equals(r.grade()))) {
                throw new ServiceException("校准等级无效");
            }
            if (STATUS_CALIBRATED.equals(task.getStatus()) && adj.getGrade().equals(task.getGrade())) {
                // 幂等跳过：同等级重复校准零写入（需求说明幂等裁决）
                continue;
            }
            if (STATUS_CALIBRATED.equals(task.getStatus()) || STATUS_CONFIRMED.equals(task.getStatus())) {
                // 终态冻结（T4-R1 Important-2 同口径）：calibrated 异等级/confirmed 是档案依据，拒
                throw new ServiceException(FREEZE_MSG);
            }
            if (!STATUS_MANAGER_DONE.equals(task.getStatus())) {
                throw new ServiceException("仅待校准任务可校准");
            }
            toApply.add(new PendingCalibrate(task, StringUtils.isBlank(task.getGrade()) ? "—" : task.getGrade()));
            task.setGrade(adj.getGrade());
            task.setStatus(STATUS_CALIBRATED);
        }
        int adjusted = 0;
        for (PendingCalibrate pending : toApply) {
            HrPerfTask task = pending.task();
            task.setUpdateBy(HrAudit.userIdStr());
            task.setUpdateTime(LocalDateTime.now());
            if (perfTaskRepository.updateById(task) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            adjusted += 1;
            HrEmployeeView emp = employeeProjectionRepository.selectEmployeeByUserId(task.getUserId());
            String empName = emp == null || StringUtils.isBlank(emp.getNickName())
                    ? String.valueOf(task.getUserId()) : emp.getNickName();
            // 留痕照 calibration.vue saveCalibrate（field=校准；前端演示态无 sourceDoc，同口径省略）
            HrChangeLogCmd log = new HrChangeLogCmd();
            log.setEntity("perfTask");
            log.setEntityId(task.getId());
            log.setEntityName(empName + " " + task.getPeriod() + " 考核任务");
            log.setField("校准");
            log.setBefore(pending.beforeGrade() + "/待校准");
            log.setAfter(task.getGrade() + "/待确认");
            changeLogService.append(log);
        }
        // 分布对照（distributionCheck 消费）：调整后全周期任务等级 vs 方案强制比例，警示不阻断
        List<TalentRules.TaskGrade> grades = new ArrayList<>();
        for (HrPerfTask t : tasks) {
            grades.add(new TalentRules.TaskGrade(t.getGrade() == null ? "" : t.getGrade()));
        }
        List<TalentRules.DistributionRow> distribution = TalentRules.distributionCheck(grades, ratios);
        boolean over = distribution.stream().anyMatch(TalentRules.DistributionRow::over);
        String message = over ? "校准完成，等级分布超出强制比例，请复核" : "校准完成，等级分布符合强制比例";
        return new CalibrateResult(message, adjusted, over, distribution);
    }

    // ==================== 内部：调薪建议/处分提示 ====================

    /**
     * 调薪建议（suggestRaise 逐字）：连续优秀 + 幂等键（留痕 sourceDoc=任务 id）+ 定薪真源基数；
     * 出参金额按 SALARY_VIEW 掩码（R49 展示侧），留痕写入侧恒掩码。
     */
    private Suggestion suggestRaise(HrPerfTask task, String empName) {
        if (!consecutiveExcellent(task)) {
            return null;
        }
        // 幂等键：状态被外部重置后重复确认不重复生成建议（前端 changeLogs.some 同口径）
        HrChangeLogQuery query = new HrChangeLogQuery();
        query.setField(FIELD_SUGGESTION);
        query.setSourceDoc(String.valueOf(task.getId()));
        if (changeLogService.page(1, 1, query).getTotal() > 0) {
            return null;
        }
        List<HrSalaryHistory> histories = salaryHistoryRepository.selectByUserId(task.getUserId());
        boolean hasBase = histories != null && histories.stream()
                .anyMatch(h -> !HrSalaries.SOURCE_PERF_SUGGESTION.equals(h.getSourceDoc()));
        // 无定薪沿革不臆造基数不生成建议（前端 latestSalary undefined 分支）
        if (!hasBase) {
            return null;
        }
        BigDecimal base = HrSalaries.latestSalary(histories);
        BigDecimal after = base.multiply(RAISE_RATE).setScale(0, RoundingMode.HALF_UP);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrSalaryHistory history = new HrSalaryHistory();
        history.setUserId(task.getUserId());
        // effectDate=建议登记日（非生效日，生效日由调薪单据决定，前端注释口径）
        history.setEffectDate(LocalDate.now());
        history.setSalary(after);
        history.setSourceDoc(HrSalaries.SOURCE_PERF_SUGGESTION);
        history.setDelFlag(FLAG_OFF);
        history.setRevision(0);
        history.setCreateBy(operator);
        history.setCreateTime(now);
        history.setUpdateBy(operator);
        history.setUpdateTime(now);
        Long historyId = salaryHistoryRepository.append(history);
        appendLog("employee", task.getUserId(), empName, FIELD_SUGGESTION,
                HrMasks.salary(base),
                HrMasks.salary(base) + "→" + HrMasks.salary(after) + "（连续优秀，建议上浮10%）", task.getId());
        boolean canSalary = permissionGate.has(HrPermissionGate.SALARY_VIEW);
        return new Suggestion(String.valueOf(historyId),
                canSalary ? base.toPlainString() : HrMasks.salary(base),
                canSalary ? after.toPlainString() : HrMasks.salary(after));
    }

    /**
     * 连续优秀判定（consecutiveExcellent 逐字）：当前任务置 confirmed 后回溯同方案同人确认周期序
     * （含当前周期，period 字符串倒序，不校验日历相邻——未确认周期不作断档），自当前周期连续 ≥2 期 S/A。
     */
    private boolean consecutiveExcellent(HrPerfTask task) {
        List<HrPerfTask> confirmed = new ArrayList<>();
        for (HrPerfTask t : perfTaskRepository.selectByUserId(task.getUserId())) {
            if (task.getPlanId().equals(t.getPlanId()) && STATUS_CONFIRMED.equals(t.getStatus())
                    && t.getPeriod() != null && t.getPeriod().compareTo(task.getPeriod()) <= 0) {
                confirmed.add(t);
            }
        }
        confirmed.sort(Comparator.comparing(HrPerfTask::getPeriod).reversed());
        if (confirmed.isEmpty() || !confirmed.get(0).getPeriod().equals(task.getPeriod())) {
            return false;
        }
        int streak = 0;
        for (HrPerfTask t : confirmed) {
            if (!EXCELLENT_GRADES.contains(t.getGrade())) {
                break;
            }
            streak += 1;
        }
        return streak >= 2;
    }

    /** 处分提示（punishmentTipOf 逐字）：仅计生效（effected）处分，奖励不入提示口径 */
    private String punishmentTipOf(Long userId) {
        HrRewardPunishment condition = new HrRewardPunishment();
        condition.setUserId(userId);
        condition.setKind(KIND_PUNISHMENT);
        condition.setApprovalStatus(DOC_EFFECTED);
        // R1 Minor-4：计数取 getTotal()（rows.size() 封顶 500 会失真）；类别集按首页样本展示
        PageResult<HrRewardPunishment> page = rewardPunishmentRepository.selectPage(1, 500, condition);
        if (page.getTotal() <= 0) {
            return null;
        }
        Set<String> categories = new LinkedHashSet<>();
        for (HrRewardPunishment rp : page.getRows()) {
            categories.add(rp.getCategory());
        }
        return "该员工存在生效处分记录 " + page.getTotal() + " 条（" + String.join("、", categories)
                + "），绩效结果与调薪建议请结合处分复核";
    }

    // ==================== 内部：门/工具 ====================

    private HrPerfTask requireTask(Long taskId) {
        if (taskId == null) {
            throw new ServiceException("考核任务 id 不能为空");
        }
        HrPerfTask task = perfTaskRepository.selectById(taskId);
        if (task == null) {
            throw new ServiceException("考核任务不存在");
        }
        return task;
    }

    private List<TalentRules.GradeRatio> parseRatios(String json) {
        List<TalentRules.GradeRatio> ratios = new ArrayList<>();
        if (StringUtils.isBlank(json) || !JsonUtils.isJsonArray(json)) {
            return ratios;
        }
        List<HrPerfPlanCmd.GradeRatioRow> rows = JsonUtils.parseArray(json, HrPerfPlanCmd.GradeRatioRow.class);
        if (rows != null) {
            for (HrPerfPlanCmd.GradeRatioRow row : rows) {
                if (row != null) {
                    ratios.add(new TalentRules.GradeRatio(row.getGrade(), row.getRatio()));
                }
            }
        }
        return ratios;
    }

    private void appendLog(String entity, Long entityId, String entityName, String field,
                           String before, String after, Long sourceTaskId) {
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity(entity);
        log.setEntityId(entityId);
        log.setEntityName(entityName);
        log.setField(field);
        log.setBefore(before);
        log.setAfter(after);
        log.setSourceDoc(String.valueOf(sourceTaskId));
        changeLogService.append(log);
    }

    /** 提示文案数字展示（去尾零，与前端 number 展示口径一致） */
    private String plain(BigDecimal n) {
        return n.stripTrailingZeros().toPlainString();
    }
}