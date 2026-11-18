package org.flowengine.hr.application.analysis.support;

import org.flowengine.hr.application.talent.support.TalentRules;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.core.entity.HrCertificate;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.entity.HrHeadcount;
import org.flowengine.hr.domain.core.entity.HrJobLevel;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261117-chenweihua：B4-T1 DashboardRules 9 纯函数边界钉死（逐字对照前端真源
 * D:\dev\oa-web\src\views\hr\demo\logic-dashboard.ts + logic-pay-report.ts monthlyCost +
 * logic.ts buildReminders/contractAlertState）。比率零分母 null 不臆造 0%、
 * 分档下界含等号归高档/未来日期入未知、同键多年度取最新/超编钳 0 不互抵、
 * 脏 net 逐条净化不传染整月、未评级不计分布、离职报名整段排除、面试候选人去重、
 * 卡片 null 透传+下钻路由逐字。改任一规则口径本类对应用例必红。
 */
@Tag("dev")
class DashboardRulesTest {

    private static final LocalDate NOW = LocalDate.parse("2026-11-17");

    private static HrEmployeeView e(long id) {
        HrEmployeeView v = new HrEmployeeView();
        v.setUserId(id);
        v.setEmpStatus("regular");
        return v;
    }

    private static HrDeptView dept(long id, Long parentId, String name) {
        HrDeptView d = new HrDeptView();
        d.setDeptId(id);
        d.setParentId(parentId);
        d.setDeptName(name);
        return d;
    }

    private static HrJobLevel level(long id, String name, String sequence) {
        HrJobLevel l = new HrJobLevel();
        l.setId(id);
        l.setName(name);
        l.setSequence(sequence);
        return l;
    }

    private static HrHeadcount hc(long deptId, long postId, int year, Integer count) {
        HrHeadcount h = new HrHeadcount();
        h.setDeptId(deptId);
        h.setPostId(postId);
        h.setYear(year);
        h.setCount(count);
        return h;
    }

    private static HrAttendanceDaily daily(String date, String status) {
        HrAttendanceDaily d = new HrAttendanceDaily();
        d.setWorkDate(LocalDate.parse(date));
        d.setStatus(status);
        return d;
    }

    private static HrPayrollRun run(long id, String month, String status) {
        HrPayrollRun r = new HrPayrollRun();
        r.setId(id);
        r.setMonth(month);
        r.setStatus(status);
        return r;
    }

    private static HrPayrollDetail detail(long runId, long userId, String net) {
        HrPayrollDetail d = new HrPayrollDetail();
        d.setRunId(runId);
        d.setUserId(userId);
        d.setNet(net == null ? null : new BigDecimal(net));
        d.setGross(BigDecimal.ZERO);
        d.setSocialPersonal(BigDecimal.ZERO);
        d.setHousingFundPersonal(BigDecimal.ZERO);
        d.setTax(BigDecimal.ZERO);
        return d;
    }

    private static HrPerfTask task(String period, String grade) {
        HrPerfTask t = new HrPerfTask();
        t.setPeriod(period);
        t.setGrade(grade);
        return t;
    }

    private static HrTrainingEnrollment enroll(long userId, String status, String credits) {
        HrTrainingEnrollment t = new HrTrainingEnrollment();
        t.setUserId(userId);
        t.setStatus(status);
        t.setCredits(credits == null ? null : new BigDecimal(credits));
        return t;
    }

    private static int countOf(List<DashboardRules.NameCount> rows, String name) {
        return rows.stream().filter(r -> r.name().equals(name)).mapToInt(DashboardRules.NameCount::count)
                .findFirst().orElse(-1);
    }

    // ===== 1. headcountStructure：在职门/桶序/分档边界/未知兜底 =====

    @Test
    void headcountStructure_离职退休不计_在职六维聚合() {
        HrEmployeeView active = e(1);
        active.setDeptId(10L);
        active.setLevelId(100L);
        active.setEducation("本科");
        active.setEntryDate(LocalDate.parse("2020-01-15"));
        active.setBirthday(LocalDate.parse("1995-06-20"));
        HrEmployeeView left = e(2);
        left.setEmpStatus("left");
        left.setDeptId(10L);
        HrEmployeeView retired = e(3);
        retired.setEmpStatus("retired");
        retired.setDeptId(10L);
        DashboardRules.HeadcountStructure s = DashboardRules.headcountStructure(new DashboardRules.StructureArgs(
                List.of(active, left, retired), List.of(dept(10, 0L, "研发部")),
                List.of(level(100, "P5", "技术")), NOW));
        assertEquals(1, countOf(s.byDept(), "研发部"));
        assertEquals(1, countOf(s.bySequence(), "技术"));
        assertEquals(1, countOf(s.byLevel(), "P5"));
        assertEquals(1, countOf(s.education(), "本科"));
        assertEquals(1, countOf(s.tenureBands(), "5-10年"), "2020-01-15→2026-11-17 整月 82 落 5-10 年");
        assertEquals(1, countOf(s.ageBands(), "31-35"), "1995-06-20→2026-11-17 周岁 31");
    }

    @Test
    void headcountStructure_司龄整月边界_差一天不满年落低档() {
        HrEmployeeView justUnder = e(1);
        justUnder.setEntryDate(LocalDate.parse("2025-11-18"));
        HrEmployeeView exact = e(2);
        exact.setEntryDate(LocalDate.parse("2025-11-17"));
        DashboardRules.HeadcountStructure s = DashboardRules.headcountStructure(new DashboardRules.StructureArgs(
                List.of(justUnder, exact), List.of(), List.of(), NOW));
        assertEquals(1, countOf(s.tenureBands(), "<1年"), "差 1 天不满 12 整月落低档");
        assertEquals(1, countOf(s.tenureBands(), "1-3年"), "恰好 12 整月含等号归高档");
    }

    @Test
    void headcountStructure_日期缺失与未来日期入未知档_固定轴全档含0() {
        HrEmployeeView noEntry = e(1);
        HrEmployeeView future = e(2);
        future.setEntryDate(LocalDate.parse("2027-01-01"));
        future.setBirthday(LocalDate.parse("2030-01-01"));
        DashboardRules.HeadcountStructure s = DashboardRules.headcountStructure(new DashboardRules.StructureArgs(
                List.of(noEntry, future), List.of(), List.of(), NOW));
        assertEquals(5 + 1, s.tenureBands().size(), "固定 5 档+未知档");
        assertEquals(2, countOf(s.tenureBands(), "未知"));
        assertEquals(0, countOf(s.tenureBands(), "<1年"), "空档仍输出（轴稳定）");
        assertEquals(2, countOf(s.ageBands(), "未知"), "生日缺失+未来生日均入未知");
        assertEquals(6 + 1, s.ageBands().size());
    }

    @Test
    void headcountStructure_未知部门职级序列兜底不丢人数() {
        HrEmployeeView orphan = e(1);
        orphan.setDeptId(99L);
        orphan.setLevelId(999L);
        DashboardRules.HeadcountStructure s = DashboardRules.headcountStructure(new DashboardRules.StructureArgs(
                List.of(orphan), List.of(dept(10, 0L, "研发部")), List.of(level(100, "P5", "技术")), NOW));
        assertEquals(1, countOf(s.byDept(), "未知部门"));
        assertEquals(1, countOf(s.byLevel(), "未知职级"));
        assertEquals(1, countOf(s.bySequence(), "未知序列"));
        assertTrue(s.byDept().stream().noneMatch(r -> r.name().equals("研发部")), "空桶不输出");
    }

    @Test
    void headcountStructure_学历固定序加额外字典序_空学历入未知() {
        HrEmployeeView a = e(1);
        a.setEducation("大专");
        HrEmployeeView b = e(2);
        b.setEducation("博士");
        HrEmployeeView c = e(3);
        c.setEducation("高中");
        HrEmployeeView d = e(4);
        d.setEducation("中专");
        HrEmployeeView f = e(5);
        f.setEducation(null);
        DashboardRules.HeadcountStructure s = DashboardRules.headcountStructure(new DashboardRules.StructureArgs(
                List.of(a, b, c, d, f), List.of(), List.of(), NOW));
        List<String> names = s.education().stream().map(DashboardRules.NameCount::name).toList();
        assertEquals(List.of("博士", "大专", "中专", "高中", "未知"), names,
                "固定序高→低（硕士/本科无数据不输出），额外值字典序，空学历未知兜底");
    }

    // ===== 2. turnoverRate：零分母/退休排除/末日离职/分子状态门 =====

    @Test
    void turnoverRate_零分母rate为null不臆造0() {
        DashboardRules.TurnoverResult r = DashboardRules.turnoverRate(
                new DashboardRules.TurnoverArgs(List.of(), "2026-11"));
        assertNull(r.rate());
        assertEquals(0, r.left());
        assertEquals(0, BigDecimal.ZERO.compareTo(r.avg()));
    }

    @Test
    void turnoverRate_退休与缺入职日期排除分母_末日离职不计月末() {
        HrEmployeeView retired = e(1);
        retired.setEmpStatus("retired");
        retired.setEntryDate(LocalDate.parse("2000-01-01"));
        HrEmployeeView noEntry = e(2);
        HrEmployeeView lastDayLeft = e(3);
        lastDayLeft.setEmpStatus("left");
        lastDayLeft.setEntryDate(LocalDate.parse("2020-01-01"));
        lastDayLeft.setLeaveDate(LocalDate.parse("2026-11-30"));
        HrEmployeeView stay = e(4);
        stay.setEntryDate(LocalDate.parse("2020-01-01"));
        DashboardRules.TurnoverResult r = DashboardRules.turnoverRate(new DashboardRules.TurnoverArgs(
                List.of(retired, noEntry, lastDayLeft, stay), "2026-11"));
        // 月初在职：lastDayLeft+stay=2；月末在职：stay=1（离职日当天起不再在职）
        assertEquals(0, new BigDecimal("1.5").compareTo(r.avg()));
        assertEquals(1, r.left());
        assertEquals(0, new BigDecimal("66.67").compareTo(r.rate()), "1/1.5×100 round2");
    }

    @Test
    void turnoverRate_分子只认left且离职日落当月() {
        HrEmployeeView leftOtherMonth = e(1);
        leftOtherMonth.setEmpStatus("left");
        leftOtherMonth.setEntryDate(LocalDate.parse("2020-01-01"));
        leftOtherMonth.setLeaveDate(LocalDate.parse("2026-10-15"));
        HrEmployeeView regularWithLeaveDate = e(2);
        regularWithLeaveDate.setEntryDate(LocalDate.parse("2020-01-01"));
        regularWithLeaveDate.setLeaveDate(LocalDate.parse("2026-11-10"));
        DashboardRules.TurnoverResult r = DashboardRules.turnoverRate(new DashboardRules.TurnoverArgs(
                List.of(leftOtherMonth, regularWithLeaveDate), "2026-11"));
        assertEquals(0, r.left(), "跨月离职与非 left 状态都不计分子");
    }

    // ===== 3. headcountUtilization：最新年度/超编钳0不互抵/零编制null =====

    @Test
    void headcountUtilization_同键多年度取最新_超编按键钳0不互抵() {
        HrEmployeeView a = e(1);
        a.setDeptId(10L);
        a.setPostId(20L);
        HrEmployeeView b = e(2);
        b.setDeptId(10L);
        b.setPostId(20L);
        HrEmployeeView c = e(3);
        c.setDeptId(11L);
        c.setPostId(20L);
        DashboardRules.UtilizationResult r = DashboardRules.headcountUtilization(new DashboardRules.UtilizationArgs(
                List.of(hc(10, 20, 2025, 5), hc(10, 20, 2026, 1), hc(11, 20, 2026, 10)),
                List.of(a, b, c)));
        assertEquals(3, r.used());
        assertEquals(11, r.total(), "2025 旧年度行不累加");
        assertEquals(1, r.over(), "键(10,20)超编1，键(11,20)余9不互抵");
        assertEquals(0, new BigDecimal("27.27").compareTo(r.rate()));
    }

    @Test
    void headcountUtilization_零编制rate为null_null编制按0() {
        DashboardRules.UtilizationResult zero = DashboardRules.headcountUtilization(
                new DashboardRules.UtilizationArgs(List.of(), List.of()));
        assertNull(zero.rate());
        DashboardRules.UtilizationResult nullCount = DashboardRules.headcountUtilization(
                new DashboardRules.UtilizationArgs(List.of(hc(10, 20, 2026, null)), List.of()));
        assertEquals(0, nullCount.total());
        assertNull(nullCount.rate());
    }

    @Test
    void headcountUtilization_离职不占编制() {
        HrEmployeeView left = e(1);
        left.setEmpStatus("left");
        left.setDeptId(10L);
        left.setPostId(20L);
        DashboardRules.UtilizationResult r = DashboardRules.headcountUtilization(
                new DashboardRules.UtilizationArgs(List.of(hc(10, 20, 2026, 3)), List.of(left)));
        assertEquals(0, r.used());
        assertEquals(0, r.over());
    }

    // ===== 4. attendanceAnomalyRate：null/rest/leave 分母口径 =====

    @Test
    void attendanceAnomalyRate_无考勤事实null_rest不计分母_leave计分母不计分子() {
        assertNull(DashboardRules.attendanceAnomalyRate(new DashboardRules.AnomalyArgs(List.of(), "2026-11")));
        BigDecimal rate = DashboardRules.attendanceAnomalyRate(new DashboardRules.AnomalyArgs(List.of(
                daily("2026-11-01", "normal"),
                daily("2026-11-02", "late"),
                daily("2026-11-03", "leave"),
                daily("2026-11-04", "rest"),
                daily("2026-11-05", "missing"),
                daily("2026-10-31", "absent")), "2026-11"));
        // 分母=normal+late+leave+missing=4（rest 剔除、跨月剔除），分子=late+missing=2
        assertEquals(0, new BigDecimal("50").compareTo(rate));
    }

    @Test
    void attendanceAnomalyRate_全rest分母0返回null() {
        assertNull(DashboardRules.attendanceAnomalyRate(new DashboardRules.AnomalyArgs(
                List.of(daily("2026-11-01", "rest")), "2026-11")));
    }

    // ===== 5. laborCostTrend + monthlyCost：paid/archived 门/脏 net 净化/月轴不丢 =====

    @Test
    void laborCostTrend_仅paid与archived计入_月轴不丢月() {
        List<DashboardRules.MonthCost> trend = DashboardRules.laborCostTrend(new DashboardRules.CostTrendArgs(
                List.of(run(1, "2026-09", "paid"), run(2, "2026-10", "draft"), run(3, "2026-11", "archived")),
                List.of(detail(1, 100, "1000.555"), detail(2, 100, "9999"), detail(3, 100, "2000")),
                List.of("2026-09", "2026-10", "2026-11")));
        assertEquals(3, trend.size());
        assertEquals(0, new BigDecimal("1000.56").compareTo(trend.get(0).cost()), "round2 到分");
        assertEquals(0, BigDecimal.ZERO.compareTo(trend.get(1).cost()), "draft 不计入，无核算月 cost=0");
        assertEquals(0, new BigDecimal("2000").compareTo(trend.get(2).cost()), "archived 计入");
    }

    @Test
    void laborCostTrend_脏net逐条净化不传染整月_不改入参实体() {
        HrPayrollDetail dirty = detail(1, 100, null);
        List<DashboardRules.MonthCost> trend = DashboardRules.laborCostTrend(new DashboardRules.CostTrendArgs(
                List.of(run(1, "2026-11", "paid")),
                List.of(dirty, detail(1, 101, "300")),
                List.of("2026-11")));
        assertEquals(0, new BigDecimal("300").compareTo(trend.get(0).cost()), "null net 按 0 参与，合法明细保留");
        assertNull(dirty.getNet(), "净化走副本，入参实体不被修改（仓储只读消费）");
    }

    @Test
    void monthlyCost_部门序列桶主数据序_未知桶兜底合计闭合() {
        HrEmployeeView emp = e(100);
        emp.setDeptId(10L);
        emp.setLevelId(100L);
        HrPayrollDetail orphan = detail(1, 999, "50");
        orphan.setGross(new BigDecimal("50"));
        HrPayrollDetail normal = detail(1, 100, "100");
        normal.setGross(new BigDecimal("100"));
        DashboardRules.MonthlyCostReport cost = DashboardRules.monthlyCost(new DashboardRules.MonthlyCostArgs(
                "2026-11", List.of(run(1, "2026-11", "paid")), List.of(normal, orphan),
                List.of(emp), List.of(dept(10, 0L, "研发部"), dept(11, 0L, "人事部")),
                List.of(level(100, "P5", "技术"))));
        assertEquals(2, cost.headcount());
        assertEquals(0, new BigDecimal("150").compareTo(cost.net()));
        assertEquals(List.of("研发部", "未知部门"), cost.byDept().stream().map(DashboardRules.CostBucket::name).toList(),
                "主数据序+未知桶排最后，空桶人事部不输出");
        assertEquals(List.of("技术", "未知序列"), cost.bySequence().stream().map(DashboardRules.CostBucket::name).toList());
        assertEquals(0, new BigDecimal("50").compareTo(cost.byDept().get(1).net()), "脏数据不丢人数合计闭合");
    }

    // ===== 6. perfDistribution：空态/未评级/规范序+未知字典序 =====

    @Test
    void perfDistribution_空任务返回空_未评级不计() {
        assertTrue(DashboardRules.perfDistribution(new DashboardRules.PerfArgs(List.of(), "2026-Q4")).isEmpty());
        assertTrue(DashboardRules.perfDistribution(new DashboardRules.PerfArgs(
                List.of(task("2026-Q4", ""), task("2026-Q4", null)), "2026-Q4")).isEmpty(),
                "空串与 null 等级均未评级不计分布");
    }

    @Test
    void perfDistribution_period过滤_规范序加未知字典序() {
        List<DashboardRules.GradeCount> dist = DashboardRules.perfDistribution(new DashboardRules.PerfArgs(
                List.of(task("2026-Q4", "B"), task("2026-Q4", "S"), task("2026-Q4", "A"),
                        task("2026-Q4", "X"), task("2026-Q4", "B"), task("2026-Q3", "S"),
                        task("2026-Q4", "A2")), "2026-Q4"));
        assertEquals(List.of("S", "A", "B", "A2", "X"), dist.stream().map(DashboardRules.GradeCount::grade).toList());
        assertEquals(2, dist.get(2).count());
    }

    // ===== 7. trainingCoverage：离职排除/completed去重/零分母null =====

    @Test
    void trainingCoverage_离职报名整段排除_completed去重_学分仅completed() {
        HrEmployeeView active1 = e(1);
        HrEmployeeView active2 = e(2);
        HrEmployeeView left = e(3);
        left.setEmpStatus("left");
        DashboardRules.TrainingCoverage r = DashboardRules.trainingCoverage(new DashboardRules.TrainingArgs(
                List.of(enroll(1, "completed", "3"), enroll(1, "completed", "2"),
                        enroll(2, "attended", "99"), enroll(3, "completed", "100")),
                List.of(active1, active2, left)));
        assertEquals(1, r.covered(), "同一员工多门 completed 去重；attended 不算覆盖；离职排除");
        assertEquals(0, new BigDecimal("50").compareTo(r.rate()), "1/2×100");
        assertEquals(0, new BigDecimal("5").compareTo(r.avgCredits()), "(3+2)/1，attended/离职学分不计");
    }

    @Test
    void trainingCoverage_在职0rate为null_covered0人均学分为null() {
        DashboardRules.TrainingCoverage noActive = DashboardRules.trainingCoverage(
                new DashboardRules.TrainingArgs(List.of(enroll(1, "completed", "3")), List.of()));
        assertNull(noActive.rate());
        assertNull(noActive.avgCredits());
        DashboardRules.TrainingCoverage noCovered = DashboardRules.trainingCoverage(
                new DashboardRules.TrainingArgs(List.of(enroll(1, "enrolled", "0")), List.of(e(1))));
        assertEquals(0, noCovered.covered());
        assertEquals(0, BigDecimal.ZERO.compareTo(noCovered.rate()));
        assertNull(noCovered.avgCredits());
    }

    // ===== 8. recruitFunnel：面试去重/需求合计/零分母null/超100不钳 =====

    @Test
    void recruitFunnel_面试候选人去重_需求人数合计null按0() {
        HrRecruitDemand d1 = new HrRecruitDemand();
        d1.setHeadcount(3);
        HrRecruitDemand d2 = new HrRecruitDemand();
        d2.setHeadcount(null);
        HrInterview i1 = new HrInterview();
        i1.setCandidateId(1L);
        HrInterview i2 = new HrInterview();
        i2.setCandidateId(1L);
        HrInterview i3 = new HrInterview();
        i3.setCandidateId(2L);
        List<TalentRules.FunnelRate> funnel = DashboardRules.recruitFunnel(new DashboardRules.FunnelArgs(
                List.of(d1, d2), List.of(new HrCandidate(), new HrCandidate(), new HrCandidate()),
                List.of(i1, i2, i3), List.of(new HrOffer()), List.of(new HrOnboarding())));
        assertEquals(List.of("需求人数", "候选人", "面试", "Offer", "入职"),
                funnel.stream().map(TalentRules.FunnelRate::name).toList());
        assertEquals(3, funnel.get(0).count());
        assertEquals(2, funnel.get(2).count(), "多轮面试同候选人只计一次");
        assertNull(funnel.get(0).rate(), "首阶段无前项恒 null");
        assertEquals(0, new BigDecimal("100").compareTo(funnel.get(1).rate()), "候选人3/需求3×100");
        assertEquals(0, new BigDecimal("66.67").compareTo(funnel.get(2).rate()), "面试2/候选人3×100 round2");
    }

    @Test
    void recruitFunnel_零分母null_人数回升超100不钳位() {
        HrInterview i1 = new HrInterview();
        i1.setCandidateId(1L);
        List<TalentRules.FunnelRate> funnel = DashboardRules.recruitFunnel(new DashboardRules.FunnelArgs(
                List.of(), List.of(new HrCandidate()), List.of(i1, i1),
                List.of(new HrOffer(), new HrOffer()), List.of()));
        assertNull(funnel.get(0).rate(), "首阶段恒 null");
        assertNull(funnel.get(1).rate(), "需求 0 零分母 null 不臆造 0%");
        assertEquals(0, new BigDecimal("100").compareTo(funnel.get(2).rate()), "面试去重后 1/1×100");
        assertEquals(0, new BigDecimal("200").compareTo(funnel.get(3).rate()), "Offer 2>面试 1 回升超 100 不钳位");
        assertEquals(0, BigDecimal.ZERO.compareTo(funnel.get(4).rate()), "前阶段非零本阶段 0：rate=0 非 null");
    }

    // ===== 9. dashboardCards：7卡逐字/null透传 =====

    @Test
    void dashboardCards_七卡键标签下钻逐字_null原样透传() {
        List<DashboardRules.DashboardCard> cards = DashboardRules.dashboardCards(new DashboardRules.CardsArgs(
                12, null, new BigDecimal("80"), null, new BigDecimal("5000"), new BigDecimal("60"), 3));
        assertEquals(7, cards.size());
        assertEquals(List.of("headcount", "turnover", "utilization", "anomaly", "laborCost", "training", "alert"),
                cards.stream().map(DashboardRules.DashboardCard::key).toList());
        assertEquals(List.of("/hr/core/roster", "/hr/core/offboarding", "/hr/core/org", "/hr/attendance/exception",
                "/hr/payroll/bank-export", "/hr/training/record", "/hr/core/reminder"),
                cards.stream().map(DashboardRules.DashboardCard::drillPath).toList());
        assertEquals("在职人数", cards.get(0).label());
        assertEquals("当月离职率（%）", cards.get(1).label());
        assertEquals("合同证照到期预警", cards.get(6).label());
        assertNull(cards.get(1).value(), "零分母 null 透传不臆造 0");
        assertNull(cards.get(3).value());
        assertEquals(0, new BigDecimal("5000").compareTo(cards.get(4).value()));
    }

    // ===== 页面侧口径：recentMonths/flowTrend/reminderAlerts =====

    @Test
    void recentMonths_近6月含当月跨年借位() {
        assertEquals(List.of("2025-12", "2026-01", "2026-02", "2026-03", "2026-04", "2026-05"),
                DashboardRules.recentMonths(6, "2026-05"));
    }

    @Test
    void flowTrend_入职含其后离职者_离职只认left状态() {
        HrEmployeeView hiredThenLeft = e(1);
        hiredThenLeft.setEmpStatus("left");
        hiredThenLeft.setEntryDate(LocalDate.parse("2026-10-05"));
        hiredThenLeft.setLeaveDate(LocalDate.parse("2026-11-20"));
        HrEmployeeView stay = e(2);
        stay.setEntryDate(LocalDate.parse("2026-11-01"));
        List<DashboardRules.FlowPoint> flow = DashboardRules.flowTrend(
                new DashboardRules.FlowArgs(List.of(hiredThenLeft, stay), List.of("2026-10", "2026-11")));
        assertEquals(1, flow.get(0).hired());
        assertEquals(0, flow.get(0).left());
        assertEquals(1, flow.get(1).hired());
        assertEquals(1, flow.get(1).left());
    }

    @Test
    void reminderAlerts_窗口含等号0与30_过期与超窗不计_状态门() {
        HrContract expiring = new HrContract();
        expiring.setId(5L);
        expiring.setContractStatus("active");
        expiring.setEndDate(NOW.plusDays(30));
        HrContract today = new HrContract();
        today.setId(6L);
        today.setContractStatus("expiring");
        today.setEndDate(NOW);
        HrContract expired = new HrContract();
        expired.setId(7L);
        expired.setContractStatus("active");
        expired.setEndDate(NOW.minusDays(1));
        HrContract far = new HrContract();
        far.setId(8L);
        far.setContractStatus("active");
        far.setEndDate(NOW.plusDays(31));
        HrContract terminated = new HrContract();
        terminated.setId(9L);
        terminated.setContractStatus("terminated");
        terminated.setEndDate(NOW.plusDays(1));
        HrCertificate cert = new HrCertificate();
        cert.setId(11L);
        cert.setExpireDate(NOW.plusDays(10));
        HrCertificate noExpire = new HrCertificate();
        noExpire.setId(12L);
        List<DashboardRules.ReminderRef> refs = DashboardRules.reminderAlerts(new DashboardRules.AlertArgs(
                List.of(expiring, today, expired, far, terminated), List.of(cert, noExpire), NOW, 30));
        assertEquals(List.of("contract-5", "contract-6", "certificate-11"),
                refs.stream().map(DashboardRules.ReminderRef::id).toList());
        assertEquals(List.of("contract", "contract", "certificate"),
                refs.stream().map(DashboardRules.ReminderRef::kind).toList());
    }
}
