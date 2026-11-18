package org.flowengine.hr.application.analysis.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.hr.application.analysis.service.DashboardService;
import org.flowengine.hr.application.analysis.support.AnalysisPages;
import org.flowengine.hr.application.analysis.support.AnalysisScope;
import org.flowengine.hr.application.analysis.support.DashboardRules;
import org.flowengine.hr.application.analysis.vo.DashboardVo;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.talent.support.TalentRules;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceDailyRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrCertificate;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.entity.HrHeadcount;
import org.flowengine.hr.domain.core.entity.HrJobLevel;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.entity.HrReminder;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrCertificateRepository;
import org.flowengine.hr.domain.core.repository.HrContractRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrHeadcountRepository;
import org.flowengine.hr.domain.core.repository.HrJobLevelRepository;
import org.flowengine.hr.domain.core.repository.HrOnboardingRepository;
import org.flowengine.hr.domain.core.repository.HrReminderRepository;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.payroll.repository.HrPayrollDetailRepository;
import org.flowengine.hr.domain.payroll.repository.HrPayrollRunRepository;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.hr.domain.talent.repository.HrInterviewRepository;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfTaskRepository;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingEnrollmentRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * 驾驶舱聚合应用服务实现（B4-T1）。
 * 20261117-chenweihua：逐字承接前端 dashboard.vue 页面侧编排——基准日/月/季本地日历口径
 * （L45-47）、近 6 个月轴（L49-56）、deptManager 本部门子树（AnalysisScope，L36-83）、
 * 漏斗链路归口（L106-130）、预警现算+已处理按 id 合并窗口定值 30 天（L133-143）、
 * 成本卡/成本图 SALARY_VIEW 掩码（L159-164/L278-283）。聚合取数经 AnalysisPages
 * 突破列表 500 页界（量级注释见其类头）；仓储只读消费不改既有域代码。
 * 只读聚合无副作用，不开事务（各仓储查询自带 del_flag 过滤）。
 */
@Service("hrDashboardService")
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final HrEmployeeProjectionRepository employeeProjectionRepository;
    private final HrJobLevelRepository jobLevelRepository;
    private final HrHeadcountRepository headcountRepository;
    private final HrAttendanceDailyRepository attendanceDailyRepository;
    private final HrPayrollRunRepository payrollRunRepository;
    private final HrPayrollDetailRepository payrollDetailRepository;
    private final HrPerfTaskRepository perfTaskRepository;
    private final HrTrainingEnrollmentRepository trainingEnrollmentRepository;
    private final HrRecruitDemandRepository recruitDemandRepository;
    private final HrJobPostingRepository jobPostingRepository;
    private final HrInterviewRepository interviewRepository;
    private final HrOfferRepository offerRepository;
    private final HrOnboardingRepository onboardingRepository;
    private final HrCandidateRepository candidateRepository;
    private final HrContractRepository contractRepository;
    private final HrCertificateRepository certificateRepository;
    private final HrReminderRepository reminderRepository;
    private final HrPermissionGate gate;
    private final AnalysisScope analysisScope;

    /** 预警窗口定值 30 天（dashboard.vue L139：驾驶舱全局概览，不随提醒中心页内配置漂移） */
    private static final int ALERT_AHEAD_DAYS = 30;
    /** 趋势月轴定值 6（dashboard.vue L56 recentMonths(6)） */
    private static final int TREND_MONTHS = 6;
    private static final String CARD_LABOR_COST = "laborCost";

    @Override
    public DashboardVo summary() {
        // 主数据 + 员工全档案（含离职/退休，聚合函数内部再做在职门）
        List<HrEmployeeView> employees = AnalysisPages.fetchAll(
                (n, s) -> employeeProjectionRepository.selectEmployeePage(n, s, null, null, null));
        List<HrDeptView> depts = employeeProjectionRepository.selectDeptList(null, null);
        List<HrJobLevel> levels = all((n, s) -> jobLevelRepository.selectPage(n, s, null));
        AnalysisScope.Scope scope = analysisScope.resolve(depts, employees);
        boolean canSalary = gate.has(HrPermissionGate.SALARY_VIEW);

        // 基准日/月/季：本地日历口径（dashboard.vue L45-47）
        LocalDate today = LocalDate.now();
        String month = YearMonth.from(today).toString();
        String perfPeriod = today.getYear() + "-Q" + ((today.getMonthValue() - 1) / 3 + 1);
        List<String> months = DashboardRules.recentMonths(TREND_MONTHS, month);

        DashboardRules.HeadcountStructure structure = DashboardRules.headcountStructure(
                new DashboardRules.StructureArgs(scope.employees(), depts, levels, today));
        DashboardRules.TurnoverResult turnover = DashboardRules.turnoverRate(
                new DashboardRules.TurnoverArgs(scope.employees(), month));
        // 编制按 deptId 子树过滤（dashboard.vue L91）
        List<HrHeadcount> headcounts = all((n, s) -> headcountRepository.selectPage(n, s, null)).stream()
                .filter(h -> scope.inDept(h.getDeptId())).toList();
        DashboardRules.UtilizationResult utilization = DashboardRules.headcountUtilization(
                new DashboardRules.UtilizationArgs(headcounts, scope.employees()));
        // 考勤日明细全历史取回、attendanceAnomalyRate 按月过滤（非 SQL 只取当月）；
        // 月范围聚合 SQL 下沉为 B4 后续待办（万人×历史月无界增长，见 AnalysisPages 类头）
        BigDecimal anomalyRate = DashboardRules.attendanceAnomalyRate(new DashboardRules.AnomalyArgs(
                scope.byUser(all((n, s) -> attendanceDailyRepository.selectPage(n, s, null)),
                        HrAttendanceDaily::getUserId), month));
        // 成本：runs 全公司核算单，明细按 userId 归口本部门（dashboard.vue L96-99）
        List<HrPayrollRun> runs = all((n, s) -> payrollRunRepository.selectPage(n, s, null));
        List<HrPayrollDetail> details = scope.byUser(
                all((n, s) -> payrollDetailRepository.selectPage(n, s, null)), HrPayrollDetail::getUserId);
        List<DashboardRules.MonthCost> costTrend = DashboardRules.laborCostTrend(
                new DashboardRules.CostTrendArgs(runs, details, months));
        List<DashboardRules.GradeCount> perfDist = DashboardRules.perfDistribution(new DashboardRules.PerfArgs(
                scope.byUser(all((n, s) -> perfTaskRepository.selectPage(n, s, null)), HrPerfTask::getUserId),
                perfPeriod));
        DashboardRules.TrainingCoverage training = DashboardRules.trainingCoverage(new DashboardRules.TrainingArgs(
                scope.byUser(all((n, s) -> trainingEnrollmentRepository.selectPage(n, s, null)),
                        HrTrainingEnrollment::getUserId), scope.employees()));
        List<TalentRules.FunnelRate> funnel = funnel(scope);
        int alertCount = alertCount(scope, today);
        int activeCount = (int) scope.employees().stream().filter(DashboardRules::isActive).count();
        BigDecimal monthCost = costTrend.isEmpty() ? BigDecimal.ZERO : costTrend.get(costTrend.size() - 1).cost();
        List<DashboardRules.DashboardCard> cards = DashboardRules.dashboardCards(new DashboardRules.CardsArgs(
                activeCount, turnover.rate(), utilization.rate(), anomalyRate, monthCost, training.rate(), alertCount));

        DashboardVo vo = new DashboardVo();
        vo.setToday(today.toString());
        vo.setMonth(month);
        vo.setPerfPeriod(perfPeriod);
        vo.setDeptScoped(!scope.manageAll());
        vo.setManagerDeptId(scope.managerDeptId());
        vo.setCanSalary(canSalary);
        vo.setActiveCount(activeCount);
        vo.setCards(cardVos(cards, canSalary));
        vo.setStructure(structure);
        vo.setTurnover(turnover);
        vo.setUtilization(utilization);
        vo.setAnomalyRate(anomalyRate);
        vo.setTraining(training);
        vo.setPerfDist(perfDist);
        vo.setFunnel(funnel);
        // 成本图掩码：无 SALARY_VIEW 逐月 cost=null（前端隐藏整图，量级不外泄）
        vo.setCostTrend(canSalary ? costTrend
                : costTrend.stream().map(c -> new DashboardRules.MonthCost(c.month(), null)).toList());
        vo.setFlowTrend(DashboardRules.flowTrend(new DashboardRules.FlowArgs(scope.employees(), months)));
        vo.setAlertCount(alertCount);
        return vo;
    }

    /** 卡片展示文本（cardText dashboard.vue L160-164）：null→—；成本无码→****（value 同步置 null 防泄露） */
    private List<DashboardVo.Card> cardVos(List<DashboardRules.DashboardCard> cards, boolean canSalary) {
        List<DashboardVo.Card> out = new ArrayList<>(cards.size());
        for (DashboardRules.DashboardCard c : cards) {
            DashboardVo.Card card = new DashboardVo.Card();
            card.setKey(c.key());
            card.setLabel(c.label());
            card.setDrillPath(c.drillPath());
            BigDecimal value = c.value();
            if (value == null) {
                card.setText("—");
            } else if (CARD_LABOR_COST.equals(c.key()) && !canSalary) {
                card.setText("****");
                value = null;
            } else {
                card.setText(value.toPlainString());
            }
            card.setValue(value);
            out.add(card);
        }
        return out;
    }

    /**
     * 漏斗部门口径（dashboard.vue L106-130）：需求按 deptId→发布单→面试/Offer 按 postingId
     * →候选人经面试/Offer 链路归口（候选人无部门字段，未进链路者不归属任何部门）；
     * 入职单自带 deptId 直接过滤。全量口径原样透传。
     */
    private List<TalentRules.FunnelRate> funnel(AnalysisScope.Scope scope) {
        List<HrRecruitDemand> demands = all((n, s) -> recruitDemandRepository.selectPage(n, s, null));
        List<HrCandidate> candidates = all((n, s) -> candidateRepository.selectPage(n, s, null));
        List<HrInterview> interviews = all((n, s) -> interviewRepository.selectPage(n, s, null));
        List<HrOffer> offers = all((n, s) -> offerRepository.selectPage(n, s, null));
        List<HrOnboarding> onboardings = all((n, s) -> onboardingRepository.selectPage(n, s, null));
        if (scope.deptIds() == null) {
            return DashboardRules.recruitFunnel(new DashboardRules.FunnelArgs(
                    demands, candidates, interviews, offers, onboardings));
        }
        List<HrJobPosting> postings = all((n, s) -> jobPostingRepository.selectPage(n, s, null));
        List<HrRecruitDemand> scopedDemands = demands.stream().filter(d -> scope.inDept(d.getDeptId())).toList();
        Set<Long> demandIds = new HashSet<>();
        for (HrRecruitDemand d : scopedDemands) {
            demandIds.add(d.getId());
        }
        Set<Long> postingIds = AnalysisScope.postingIdsOf(postings, demandIds);
        List<HrInterview> scopedInterviews = interviews.stream()
                .filter(i -> postingIds.contains(i.getPostingId())).toList();
        List<HrOffer> scopedOffers = offers.stream().filter(o -> postingIds.contains(o.getPostingId())).toList();
        Set<Long> candIds = new HashSet<>();
        for (HrInterview i : scopedInterviews) {
            candIds.add(i.getCandidateId());
        }
        for (HrOffer o : scopedOffers) {
            candIds.add(o.getCandidateId());
        }
        List<HrCandidate> scopedCandidates = candidates.stream().filter(c -> candIds.contains(c.getId())).toList();
        List<HrOnboarding> scopedOnboardings = onboardings.stream()
                .filter(o -> scope.inDept(o.getDeptId())).toList();
        return DashboardRules.recruitFunnel(new DashboardRules.FunnelArgs(
                scopedDemands, scopedCandidates, scopedInterviews, scopedOffers, scopedOnboardings));
    }

    /**
     * 预警数（dashboard.vue L133-143）：合同/证照到期未处理条数。reminderAlerts 现算
     * （buildReminders contract/certificate 分支）+ hr_reminder 已处理事实按 id 合并。
     * 已处理 id 取台账行主键字符串（前端 hdb.reminders 后台态同口径——台账雪花 id 与
     * 现算确定性键 contract-${id} 不同域时合并自然不命中，与前端后台态行为一致，
     * 见 b4-t1-report 疑虑节）。
     */
    private int alertCount(AnalysisScope.Scope scope, LocalDate today) {
        List<HrContract> contracts = scope.byUser(
                all((n, s) -> contractRepository.selectPage(n, s, null)), HrContract::getUserId);
        List<HrCertificate> certificates = scope.byUser(
                all((n, s) -> certificateRepository.selectPage(n, s, null)), HrCertificate::getUserId);
        List<DashboardRules.ReminderRef> fresh = DashboardRules.reminderAlerts(
                new DashboardRules.AlertArgs(contracts, certificates, today, ALERT_AHEAD_DAYS));
        Set<String> handled = new HashSet<>();
        for (HrReminder r : all((n, s) -> reminderRepository.selectPage(n, s, null))) {
            if (Boolean.TRUE.equals(r.getHandled())) {
                handled.add(String.valueOf(r.getId()));
            }
        }
        return (int) fresh.stream().filter(r -> !handled.contains(r.id())).count();
    }

    /** 实体仓储全量取数（condition=null 不过滤，AnalysisPages 循环翻页突破 500 页界） */
    private <T> List<T> all(BiFunction<Integer, Integer, PageResult<T>> pageFn) {
        return AnalysisPages.fetchAll(pageFn);
    }
}
