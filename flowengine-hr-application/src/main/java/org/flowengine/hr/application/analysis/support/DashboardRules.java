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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * 驾驶舱聚合纯函数（B4-T1，静态无状态）。
 * 20261117-chenweihua：逐字移植前端真源 D:\dev\oa-web\src\views\hr\demo\logic-dashboard.ts
 * 9 函数（headcountStructure L140 / turnoverRate L185 / headcountUtilization L211 /
 * attendanceAnomalyRate L238 / laborCostTrend L249 / perfDistribution L264 /
 * trainingCoverage L278 / recruitFunnel L297 / dashboardCards L316），
 * 依赖口径消费既有冻结实现不建第二份：headcountUsage（logic.ts L55）本地移植、
 * monthlyCost（logic-pay-report.ts L89）本地移植（ReportService 薪酬汇总共用）、
 * funnelRates/creditsSum 消费 TalentRules（B3 冻结）。
 *
 * <p>入参为仓储全量聚合后的统计量/列表（AnalysisPages 突破列表 500 页界取数，量级见其注释）；
 * 比率零分母一律 null（展示侧落「—」不臆造 0%），BigDecimal null 等价前端非有限数值按 0 参与
 * （num 先例）；维度桶只输出有数据的（monthlyCost 先例），分档轴固定全档输出含 0
 * （图表轴稳定，空态不塌陷）。日期入参 LocalDate（前端 yyyy-MM-dd 字符串同历法语义），
 * 整月差/周岁按「日不足再减 1」口径（logic-dashboard monthDiff L54），不引时钟——
 * now 由调用方注入，测试与回放场景固定 now 即可完全复现。
 */
public final class DashboardRules {

    private DashboardRules() {
    }

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    /** 中间除法 10 位 HALF_UP 吸收截断噪声（终值 round2，照 B2/B3 口径） */
    private static final int CALC_SCALE = 10;

    private static final String STATUS_REGULAR = "regular";
    private static final String STATUS_PROBATION = "probation";
    private static final String STATUS_LEFT = "left";
    private static final String STATUS_RETIRED = "retired";

    // ==================== 公共口径助手（logic-dashboard L42-68 逐字） ====================

    /** 非有限入参按 0 参与（num L42）：BigDecimal 域 null 等价前端 NaN/Infinity */
    private static BigDecimal num(BigDecimal n) {
        return n == null ? BigDecimal.ZERO : n;
    }

    private static int num(Integer n) {
        return n == null ? 0 : n;
    }

    /** 比率收敛两位小数（round2 L45，HALF_UP 照 PayrollRules.round2 先例） */
    public static BigDecimal round2(BigDecimal n) {
        return n == null ? BigDecimal.ZERO : n.setScale(2, RoundingMode.HALF_UP);
    }

    /** 在职口径全模块统一：试用+正式（isActive L49，离职/退休不占编制、不参与结构统计） */
    public static boolean isActive(HrEmployeeView e) {
        return STATUS_REGULAR.equals(e.getEmpStatus()) || STATUS_PROBATION.equals(e.getEmpStatus());
    }

    /** id 键归一：null → 空串（前端字符串 id 域空串语义，未知桶兜底不丢人数） */
    private static String key(Long id) {
        return id == null ? "" : String.valueOf(id);
    }

    /**
     * 整月差（monthDiff L54）：日不足再减 1——司龄/年龄按整月/周岁而非天数近似，
     * 保证「差 1 天不满一年」落低档。LocalDate 分量运算等价前端纯字符串切片，无时区漂移。
     */
    public static int monthDiff(LocalDate from, LocalDate now) {
        int m = (now.getYear() - from.getYear()) * 12 + (now.getMonthValue() - from.getMonthValue());
        if (now.getDayOfMonth() < from.getDayOfMonth()) {
            m -= 1;
        }
        return m;
    }

    /** 比率百分比：分子/分母×100 round2（分母≤0 由调用方先行判 null，不臆造 0%） */
    private static BigDecimal percent(long numerator, BigDecimal denominator) {
        return round2(BigDecimal.valueOf(numerator).multiply(HUNDRED)
                .divide(denominator, CALC_SCALE, RoundingMode.HALF_UP));
    }

    // ==================== 出参形状 ====================

    /** 维度桶行（NameCount L22） */
    public record NameCount(String name, int count) {
    }

    /** 人数结构六维（HeadcountStructure L26） */
    public record HeadcountStructure(List<NameCount> byDept, List<NameCount> bySequence, List<NameCount> byLevel,
                                     List<NameCount> tenureBands, List<NameCount> ageBands, List<NameCount> education) {
    }

    /** 卡片（DashboardCard L34）：value null 原样透传（零分母展示侧落「—」） */
    public record DashboardCard(String key, String label, BigDecimal value, String drillPath) {
    }

    public record StructureArgs(List<HrEmployeeView> employees, List<HrDeptView> depts,
                                List<HrJobLevel> levels, LocalDate now) {
    }

    public record TurnoverArgs(List<HrEmployeeView> employees, String month) {
    }

    /** 离职率结果（L185）：rate null=零分母；avg 月平均在职（可 .5） */
    public record TurnoverResult(BigDecimal rate, int left, BigDecimal avg) {
    }

    public record UtilizationArgs(List<HrHeadcount> headcounts, List<HrEmployeeView> employees) {
    }

    /** 编制使用率结果（L211）：over=Σ按键超编钳 0 累加（部门间余缺不互抵） */
    public record UtilizationResult(int used, int total, BigDecimal rate, int over) {
    }

    public record AnomalyArgs(List<HrAttendanceDaily> daily, String month) {
    }

    public record CostTrendArgs(List<HrPayrollRun> runs, List<HrPayrollDetail> details, List<String> months) {
    }

    /** 成本趋势点（L249）：无 paid/archived 核算的月份 cost=0（月份轴不丢月） */
    public record MonthCost(String month, BigDecimal cost) {
    }

    public record PerfArgs(List<HrPerfTask> tasks, String period) {
    }

    public record GradeCount(String grade, int count) {
    }

    public record TrainingArgs(List<HrTrainingEnrollment> enrollments, List<HrEmployeeView> employees) {
    }

    /** 培训覆盖结果（L278）：在职 0 → rate=null，covered 0 → avgCredits=null */
    public record TrainingCoverage(int covered, BigDecimal rate, BigDecimal avgCredits) {
    }

    public record FunnelArgs(List<HrRecruitDemand> demands, List<HrCandidate> candidates,
                             List<HrInterview> interviews, List<HrOffer> offers, List<HrOnboarding> onboardings) {
    }

    public record CardsArgs(int activeCount, BigDecimal turnoverRate, BigDecimal utilizationRate,
                            BigDecimal anomalyRate, BigDecimal monthCost, BigDecimal trainingRate, int alertCount) {
    }

    public record FlowArgs(List<HrEmployeeView> employees, List<String> months) {
    }

    /** 入离职趋势点（dashboard.vue L186-192 页面侧逐月计数口径，服务端同口径移植） */
    public record FlowPoint(String month, int hired, int left) {
    }

    /** 预警引用（buildReminders contract/certificate 分支产物，alertCount 只消费 id/kind） */
    public record ReminderRef(String id, String kind) {
    }

    public record AlertArgs(List<HrContract> contracts, List<HrCertificate> certificates,
                            LocalDate now, int aheadDays) {
    }

    // ==================== 1. headcountStructure（L140-179） ====================

    /** 司龄分档（TENURE_BANDS L96）：下界含等号归高档，整月口径 */
    private static final int[][] TENURE_BANDS = {{0, 12}, {12, 36}, {36, 60}, {60, 120}, {120, Integer.MAX_VALUE}};
    private static final String[] TENURE_NAMES = {"<1年", "1-3年", "3-5年", "5-10年", "≥10年"};
    /** 年龄分档（AGE_BANDS L103）：周岁口径 */
    private static final int[][] AGE_BANDS = {{0, 25}, {25, 31}, {31, 36}, {36, 41}, {41, 51}, {51, Integer.MAX_VALUE}};
    private static final String[] AGE_NAMES = {"<25", "25-30", "31-35", "36-40", "41-50", ">50"};
    /** 学历固定序（L149）：高→低，其余学历值按字典序排后 */
    private static final List<String> EDU_ORDER = List.of("博士", "硕士", "本科", "大专");

    /**
     * 人数结构：在职口径六维聚合（L140）。桶序随 depts/levels 主数据（确定性输出）；
     * 司龄=入职至今整月、年龄=出生至今周岁；日期缺失或未来日期（差值为负，无档可归）
     * 一律入「未知」档，不臆造司龄/年龄、不误归最高档（bandOf L113 注释口径）。
     */
    public static HeadcountStructure headcountStructure(StructureArgs args) {
        LocalDate now = args.now() == null ? LocalDate.now() : args.now();
        List<HrEmployeeView> active = args.employees().stream().filter(DashboardRules::isActive).toList();
        Map<Long, HrJobLevel> levelMap = new LinkedHashMap<>();
        for (HrJobLevel l : args.levels()) {
            levelMap.put(l.getId(), l);
        }
        // 学历额外值：非空且不在固定序内，去重字典序（L150 extraEdu）
        Set<String> extraEdu = new TreeSet<>();
        for (HrEmployeeView e : active) {
            String edu = e.getEducation() == null ? "" : e.getEducation();
            if (!edu.isEmpty() && !EDU_ORDER.contains(edu)) {
                extraEdu.add(edu);
            }
        }
        List<OrderKey> eduOrder = new ArrayList<>();
        for (String v : EDU_ORDER) {
            eduOrder.add(new OrderKey(v, v));
        }
        for (String v : extraEdu) {
            eduOrder.add(new OrderKey(v, v));
        }
        // 序列主数据序：levels 出现序去重（L160 [...new Set(levels.map(sequence))]）
        List<OrderKey> seqOrder = new ArrayList<>();
        Set<String> seenSeq = new LinkedHashSet<>();
        for (HrJobLevel l : args.levels()) {
            String seq = l.getSequence() == null ? "" : l.getSequence();
            if (seenSeq.add(seq)) {
                seqOrder.add(new OrderKey(seq, seq));
            }
        }
        return new HeadcountStructure(
                bucketsOf(active, args.depts().stream().map(d -> new OrderKey(key(d.getDeptId()), d.getDeptName())).toList(),
                        e -> key(e.getDeptId()), "未知部门"),
                bucketsOf(active, seqOrder, e -> {
                    HrJobLevel l = e.getLevelId() == null ? null : levelMap.get(e.getLevelId());
                    return l == null || l.getSequence() == null ? "" : l.getSequence();
                }, "未知序列"),
                bucketsOf(active, args.levels().stream().map(l -> new OrderKey(key(l.getId()), l.getName())).toList(),
                        e -> key(e.getLevelId()), "未知职级"),
                bandOf(active, TENURE_BANDS, TENURE_NAMES,
                        e -> e.getEntryDate() == null ? null : monthDiff(e.getEntryDate(), now)),
                bandOf(active, AGE_BANDS, AGE_NAMES,
                        e -> e.getBirthday() == null ? null : Math.floorDiv(monthDiff(e.getBirthday(), now), 12)),
                bucketsOf(active, eduOrder, e -> e.getEducation() == null ? "" : e.getEducation(), "未知"));
    }

    private record OrderKey(String key, String name) {
    }

    /**
     * 维度桶（bucketsOf L71）：主数据顺序输出，只保留有数据的桶，
     * 未知桶（找不到归属/学历为空）排最后兜底不丢人数。
     */
    private static List<NameCount> bucketsOf(List<HrEmployeeView> active, List<OrderKey> order,
                                             Function<HrEmployeeView, String> keyOf, String unknownName) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (HrEmployeeView e : active) {
            counts.merge(keyOf.apply(e), 1, Integer::sum);
        }
        List<NameCount> rows = new ArrayList<>();
        Set<String> known = new HashSet<>();
        for (OrderKey o : order) {
            known.add(o.key());
            int c = counts.getOrDefault(o.key(), 0);
            if (c > 0) {
                rows.add(new NameCount(o.name(), c));
            }
        }
        int unknown = 0;
        for (Map.Entry<String, Integer> en : counts.entrySet()) {
            if (!known.contains(en.getKey())) {
                unknown += en.getValue();
            }
        }
        if (unknown > 0) {
            rows.add(new NameCount(unknownName, unknown));
        }
        return rows;
    }

    /**
     * 分档（bandOf L113）：下界含等号归高档；值 null（日期缺失）或无档可归（未来日期负值）
     * 入「未知」档。固定轴全档输出（含 0），未知档仅有数据时追加。
     */
    private static List<NameCount> bandOf(List<HrEmployeeView> active, int[][] bands, String[] names,
                                          Function<HrEmployeeView, Integer> valueOf) {
        int[] counts = new int[bands.length];
        int unknown = 0;
        for (HrEmployeeView e : active) {
            Integer v = valueOf.apply(e);
            if (v == null) {
                unknown += 1;
                continue;
            }
            int idx = -1;
            for (int i = 0; i < bands.length; i += 1) {
                if (v >= bands[i][0] && v < bands[i][1]) {
                    idx = i;
                    break;
                }
            }
            if (idx < 0) {
                unknown += 1;
                continue;
            }
            counts[idx] += 1;
        }
        List<NameCount> rows = new ArrayList<>();
        for (int i = 0; i < bands.length; i += 1) {
            rows.add(new NameCount(names[i], counts[i]));
        }
        if (unknown > 0) {
            rows.add(new NameCount("未知", unknown));
        }
        return rows;
    }

    // ==================== 2. turnoverRate（L185-206） ====================

    /**
     * 离职率：rate=当月离职人数/月平均在职×100（round2），avg=(月初在职+月末在职)/2。
     * 在职按日期重建：入职≤当日且（无离职日或离职日>当日）——离职日当天起不再在职
     * （末日离职不计月末）；退休无离职日期投影，整段排除（计入会虚增分母）；
     * 入职日期缺失同样排除不臆造。分子只认 empStatus=left 且离职日落在当月；
     * avg≤0 时 rate=null（零分母不臆造 0%）。
     */
    public static TurnoverResult turnoverRate(TurnoverArgs args) {
        YearMonth ym = YearMonth.parse(args.month());
        LocalDate begin = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        int left = 0;
        for (HrEmployeeView e : args.employees()) {
            if (STATUS_LEFT.equals(e.getEmpStatus()) && e.getLeaveDate() != null
                    && YearMonth.from(e.getLeaveDate()).equals(ym)) {
                left += 1;
            }
        }
        BigDecimal avg = BigDecimal.valueOf(activeOn(args.employees(), begin) + activeOn(args.employees(), end))
                .divide(TWO);
        BigDecimal rate = avg.signum() > 0 ? percent(left, avg) : null;
        return new TurnoverResult(rate, left, avg);
    }

    /** 指定日在职重建（L195 activeOn）：退休整段排除、入职缺失排除、离职日当天起不再在职 */
    private static int activeOn(List<HrEmployeeView> employees, LocalDate date) {
        int n = 0;
        for (HrEmployeeView e : employees) {
            if (STATUS_RETIRED.equals(e.getEmpStatus()) || e.getEntryDate() == null) {
                continue;
            }
            if (!e.getEntryDate().isAfter(date) && (e.getLeaveDate() == null || e.getLeaveDate().isAfter(date))) {
                n += 1;
            }
        }
        return n;
    }

    // ==================== 3. headcountUtilization（L211-233） ====================

    /**
     * 编制使用率：dept+post 键、在职占用口径唯一（headcountUsage logic.ts L55 本地移植）。
     * 同键多年度只取最新年度（跨年编制行累加会重复计数）；无编制行的岗位不计 used
     * （无编制约束）；over=Σ按键超编钳 0 累加（部门间余缺不互抵，互抵会掩盖单键超编）；
     * total≤0 时 rate=null。
     */
    public static UtilizationResult headcountUtilization(UtilizationArgs args) {
        Map<String, HrHeadcount> latest = new LinkedHashMap<>();
        for (HrHeadcount h : args.headcounts()) {
            String k = key(h.getDeptId()) + "|" + key(h.getPostId());
            HrHeadcount cur = latest.get(k);
            if (cur == null || num(h.getYear()) > num(cur.getYear())) {
                latest.put(k, h);
            }
        }
        int used = 0;
        int total = 0;
        int over = 0;
        for (HrHeadcount h : latest.values()) {
            int onboard = 0;
            for (HrEmployeeView e : args.employees()) {
                if (Objects.equals(e.getDeptId(), h.getDeptId()) && Objects.equals(e.getPostId(), h.getPostId())
                        && isActive(e)) {
                    onboard += 1;
                }
            }
            int count = num(h.getCount());
            used += onboard;
            total += count;
            over += Math.max(0, onboard - count);
        }
        BigDecimal rate = total > 0 ? percent(used, BigDecimal.valueOf(total)) : null;
        return new UtilizationResult(used, total, rate, over);
    }

    // ==================== 4. attendanceAnomalyRate（L238-243） ====================

    /** 异常日状态集（L241）：late/early/absent/missing（leave 计分母不计分子） */
    private static final Set<String> ANOMALY_STATUS = Set.of("late", "early", "absent", "missing");

    /**
     * 考勤异常率：异常日/应出勤日×100（round2）。分母=当月日汇总中 status≠rest 的行
     * （休息日无出勤义务；leave 是应出勤但请假，计分母不计分子）；
     * 分母为 0 返回 null（无考勤事实不臆造 0%）。
     */
    public static BigDecimal attendanceAnomalyRate(AnomalyArgs args) {
        YearMonth ym = YearMonth.parse(args.month());
        int should = 0;
        int anomaly = 0;
        for (HrAttendanceDaily d : args.daily()) {
            if (d.getWorkDate() == null || !YearMonth.from(d.getWorkDate()).equals(ym)) {
                continue;
            }
            if (!"rest".equals(d.getStatus())) {
                should += 1;
            }
            if (ANOMALY_STATUS.contains(d.getStatus())) {
                anomaly += 1;
            }
        }
        return should > 0 ? percent(anomaly, BigDecimal.valueOf(should)) : null;
    }

    // ==================== 5. laborCostTrend（L249-259）+ monthlyCost 依赖 ====================

    /**
     * 人力成本趋势：逐月消费 monthlyCost 的净 pay 合计（paid/archived 计入口径唯一，
     * 不建第二份聚合）。只取总额 net，部门/序列桶与总额无关，故主数据传空列表即可；
     * 无 paid/archived 核算的月份 cost=0（月份轴由调用方给定，不丢月）。
     * 边界逐条净化脏 net（null 等价前端 NaN/Infinity 按 0 参与，num 先例「单人脏数据
     * 不传染整批」）：monthlyCost 的 round2 只对合计兜底，一条脏 net 会把整月合法明细清成 0。
     * 净化走副本不改入参实体（仓储只读消费纪律）。
     */
    public static List<MonthCost> laborCostTrend(CostTrendArgs args) {
        List<HrPayrollDetail> details = new ArrayList<>(args.details().size());
        for (HrPayrollDetail d : args.details()) {
            if (d.getNet() == null) {
                HrPayrollDetail copy = new HrPayrollDetail();
                copy.setRunId(d.getRunId());
                copy.setUserId(d.getUserId());
                copy.setGross(d.getGross());
                copy.setSocialPersonal(d.getSocialPersonal());
                copy.setHousingFundPersonal(d.getHousingFundPersonal());
                copy.setTax(d.getTax());
                copy.setNet(BigDecimal.ZERO);
                details.add(copy);
            } else {
                details.add(d);
            }
        }
        List<MonthCost> rows = new ArrayList<>();
        for (String m : args.months()) {
            MonthlyCostReport cost = monthlyCost(new MonthlyCostArgs(m, args.runs(), details,
                    List.of(), List.of(), List.of()));
            rows.add(new MonthCost(m, cost.net()));
        }
        return rows;
    }

    /** 成本桶（CostBucket logic-pay-report.ts L11） */
    public record CostBucket(String key, String name, int headcount, BigDecimal gross, BigDecimal net,
                             BigDecimal socialPersonal, BigDecimal housingFundPersonal, BigDecimal tax) {
    }

    /** 月度成本报告（MonthlyCostReport L21） */
    public record MonthlyCostReport(String month, int headcount, BigDecimal gross, BigDecimal net,
                                    BigDecimal socialPersonal, BigDecimal housingFundPersonal, BigDecimal tax,
                                    List<CostBucket> byDept, List<CostBucket> bySequence) {
    }

    public record MonthlyCostArgs(String month, List<HrPayrollRun> runs, List<HrPayrollDetail> details,
                                  List<HrEmployeeView> employees, List<HrDeptView> depts, List<HrJobLevel> levels) {
    }

    /** 成本口径 run 状态门（L49 costRunIds）：仅 paid/archived 计入实际发生的人力成本 */
    private static final Set<String> COST_RUN_STATUS = Set.of("paid", "archived");

    /**
     * 月度人力成本（logic-pay-report.ts L89-129 monthlyCost 逐字移植，B4-T1 本地落地——
     * B2 后端未移植此函数，驾驶舱成本趋势与报表薪酬汇总共用本出口不建第二份口径）：
     * 总合计 + 部门/序列两维聚合。桶顺序随 depts/levels 主数据顺序（确定性输出），
     * 只输出有明细的桶；员工缺失/归属缺失入「未知」桶兜底（脏数据不丢人数，合计仍闭合）。
     * 仅 paid/archived 核算单计入（draft/calculated/approved 未发放不计入，
     * 避免把未审定预算当实际成本）；同月多张 scope 不重叠的 run 明细直接累加。
     */
    public static MonthlyCostReport monthlyCost(MonthlyCostArgs args) {
        Set<Long> runIds = new HashSet<>();
        for (HrPayrollRun r : args.runs()) {
            if (args.month().equals(r.getMonth()) && COST_RUN_STATUS.contains(r.getStatus())) {
                runIds.add(r.getId());
            }
        }
        Map<Long, HrEmployeeView> empMap = new LinkedHashMap<>();
        for (HrEmployeeView e : args.employees()) {
            empMap.put(e.getUserId(), e);
        }
        Map<Long, HrJobLevel> levelMap = new LinkedHashMap<>();
        for (HrJobLevel l : args.levels()) {
            levelMap.put(l.getId(), l);
        }
        Bucket total = new Bucket(args.month(), args.month());
        Map<String, Bucket> deptBuckets = new LinkedHashMap<>();
        Map<String, Bucket> seqBuckets = new LinkedHashMap<>();
        for (HrPayrollDetail d : args.details()) {
            if (d.getRunId() == null || !runIds.contains(d.getRunId())) {
                continue;
            }
            total.add(d);
            HrEmployeeView emp = d.getUserId() == null ? null : empMap.get(d.getUserId());
            String deptId = emp == null ? "" : key(emp.getDeptId());
            Bucket dept = deptBuckets.get(deptId);
            if (dept == null) {
                String name = args.depts().stream()
                        .filter(x -> deptId.equals(key(x.getDeptId())))
                        .map(HrDeptView::getDeptName).findFirst().orElse("未知部门");
                dept = new Bucket(deptId, name);
                deptBuckets.put(deptId, dept);
            }
            dept.add(d);
            HrJobLevel level = emp == null || emp.getLevelId() == null ? null : levelMap.get(emp.getLevelId());
            String seq = level == null || level.getSequence() == null ? "" : level.getSequence();
            Bucket seqBucket = seqBuckets.get(seq);
            if (seqBucket == null) {
                seqBucket = new Bucket(seq, seq.isEmpty() ? "未知序列" : seq);
                seqBuckets.put(seq, seqBucket);
            }
            seqBucket.add(d);
        }
        // 主数据顺序输出，未知桶（key=''）排最后；空桶不进报表（L115-127）
        List<String> deptOrder = new ArrayList<>(args.depts().stream().map(x -> key(x.getDeptId())).toList());
        deptOrder.add("");
        List<String> seqOrder = new ArrayList<>(new LinkedHashSet<>(args.levels().stream()
                .map(l -> l.getSequence() == null ? "" : l.getSequence()).toList()));
        seqOrder.add("");
        return new MonthlyCostReport(args.month(), total.headcount, round2(total.gross), round2(total.net),
                round2(total.socialPersonal), round2(total.housingFundPersonal), round2(total.tax),
                deptOrder.stream().filter(deptBuckets::containsKey).map(k -> deptBuckets.get(k).freeze()).toList(),
                seqOrder.stream().filter(seqBuckets::containsKey).map(k -> seqBuckets.get(k).freeze()).toList());
    }

    /** 成本累加器（addToBucket L61 / finalizeBucket L69）：金额一律 round2 到分 */
    private static final class Bucket {
        private final String key;
        private final String name;
        private int headcount;
        private BigDecimal gross = BigDecimal.ZERO;
        private BigDecimal net = BigDecimal.ZERO;
        private BigDecimal socialPersonal = BigDecimal.ZERO;
        private BigDecimal housingFundPersonal = BigDecimal.ZERO;
        private BigDecimal tax = BigDecimal.ZERO;

        private Bucket(String key, String name) {
            this.key = key;
            this.name = name;
        }

        private void add(HrPayrollDetail d) {
            headcount += 1;
            gross = gross.add(num(d.getGross()));
            net = net.add(num(d.getNet()));
            socialPersonal = socialPersonal.add(num(d.getSocialPersonal()));
            housingFundPersonal = housingFundPersonal.add(num(d.getHousingFundPersonal()));
            tax = tax.add(num(d.getTax()));
        }

        private CostBucket freeze() {
            return new CostBucket(key, name, headcount, round2(gross), round2(net),
                    round2(socialPersonal), round2(housingFundPersonal), round2(tax));
        }
    }

    // ==================== 6. perfDistribution（L264-272） ====================

    /** 等级规范序（L269，seed-talent gradeRatios 冻结序） */
    private static final List<String> GRADE_CANONICAL = List.of("S", "A", "B", "C", "D");

    /**
     * 绩效等级分布：按 period 过滤后计各等级任务数。未评级（grade 空串，后端 null 同义——
     * 校准期未评不是等级事实）不计入分布；输出按 S/A/B/C/D 规范序，未知等级按字典序排后；
     * 只输出有数据的等级，无匹配任务返回空列表（空态由展示侧承担）。
     */
    public static List<GradeCount> perfDistribution(PerfArgs args) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (HrPerfTask t : args.tasks()) {
            if (args.period().equals(t.getPeriod()) && t.getGrade() != null && !t.getGrade().isEmpty()) {
                counts.merge(t.getGrade(), 1, Integer::sum);
            }
        }
        List<String> ordered = new ArrayList<>(GRADE_CANONICAL.stream().filter(counts::containsKey).toList());
        ordered.addAll(new TreeSet<>(counts.keySet().stream().filter(g -> !GRADE_CANONICAL.contains(g)).toList()));
        return ordered.stream().map(g -> new GradeCount(g, counts.get(g))).toList();
    }

    // ==================== 7. trainingCoverage（L278-292） ====================

    /**
     * 培训覆盖：covered=有 completed 报名的在职员工去重人数（enrolled/attended 未完成
     * 不算覆盖，cancelled 更不算）；rate=covered/在职人数×100；avgCredits=学分合计/covered
     * （record.vue 人均学分口径，学分消费 TalentRules.creditsSum 只计 completed）。
     * 离职员工的报名整段排除（覆盖与学分同口径，否则分子含离职者会虚高）；
     * 在职 0 → rate=null，covered 0 → avgCredits=null。
     */
    public static TrainingCoverage trainingCoverage(TrainingArgs args) {
        Set<Long> activeIds = new HashSet<>();
        for (HrEmployeeView e : args.employees()) {
            if (isActive(e)) {
                activeIds.add(e.getUserId());
            }
        }
        List<HrTrainingEnrollment> scoped = args.enrollments().stream()
                .filter(e -> activeIds.contains(e.getUserId())).toList();
        Set<Long> coveredIds = new HashSet<>();
        List<TalentRules.EnrollmentCredit> credits = new ArrayList<>();
        for (HrTrainingEnrollment e : scoped) {
            if ("completed".equals(e.getStatus())) {
                coveredIds.add(e.getUserId());
            }
            credits.add(new TalentRules.EnrollmentCredit(e.getStatus(), e.getCredits()));
        }
        int covered = coveredIds.size();
        BigDecimal totalCredits = TalentRules.creditsSum(credits);
        BigDecimal rate = !activeIds.isEmpty() ? percent(covered, BigDecimal.valueOf(activeIds.size())) : null;
        BigDecimal avgCredits = covered > 0
                ? round2(totalCredits.divide(BigDecimal.valueOf(covered), CALC_SCALE, RoundingMode.HALF_UP))
                : null;
        return new TrainingCoverage(covered, rate, avgCredits);
    }

    // ==================== 8. recruitFunnel（L297-311） ====================

    /**
     * 招聘漏斗：需求人数（Σ需求 headcount）→候选人→面试（候选人去重，多轮只计一次）
     * →Offer→入职。演示期单据量口径：各集合全量计入不做状态门（状态过滤由各列表页承担，
     * 漏斗展示招聘全链路存量）；转化率消费 TalentRules.funnelRates（首阶段/零分母 null、
     * 人数回升可超 100 不钳位，口径唯一）。
     */
    public static List<TalentRules.FunnelRate> recruitFunnel(FunnelArgs args) {
        int demandHeadcount = 0;
        for (HrRecruitDemand d : args.demands()) {
            demandHeadcount += num(d.getHeadcount());
        }
        Set<Long> interviewed = new HashSet<>();
        for (HrInterview i : args.interviews()) {
            interviewed.add(i.getCandidateId());
        }
        return TalentRules.funnelRates(List.of(
                new TalentRules.FunnelStage("需求人数", demandHeadcount),
                new TalentRules.FunnelStage("候选人", args.candidates().size()),
                new TalentRules.FunnelStage("面试", interviewed.size()),
                new TalentRules.FunnelStage("Offer", args.offers().size()),
                new TalentRules.FunnelStage("入职", args.onboardings().size())));
    }

    // ==================== 9. dashboardCards（L316-335） ====================

    /**
     * 卡片矩阵：聚合值透传+下钻路由映射（页面先算各聚合再喂卡片，卡片层不重复聚合）。
     * null 原样透传（零分母展示侧落「—」）。drillPath 映射 /hr 既有列表路由：
     * 成本卡落 bank-export（薪酬报表是其 tab，不另立路由）；预警卡落 reminder（P0 提醒中心）。
     */
    public static List<DashboardCard> dashboardCards(CardsArgs args) {
        return List.of(
                new DashboardCard("headcount", "在职人数", BigDecimal.valueOf(args.activeCount()), "/hr/core/roster"),
                new DashboardCard("turnover", "当月离职率（%）", args.turnoverRate(), "/hr/core/offboarding"),
                new DashboardCard("utilization", "编制使用率（%）", args.utilizationRate(), "/hr/core/org"),
                new DashboardCard("anomaly", "考勤异常率（%）", args.anomalyRate(), "/hr/attendance/exception"),
                new DashboardCard("laborCost", "当月人力成本（元）", args.monthCost(), "/hr/payroll/bank-export"),
                new DashboardCard("training", "培训覆盖率（%）", args.trainingRate(), "/hr/training/record"),
                new DashboardCard("alert", "合同证照到期预警", BigDecimal.valueOf(args.alertCount()), "/hr/core/reminder"));
    }

    // ==================== 页面侧口径移植（dashboard.vue） ====================

    /**
     * 近 n 个月轴含当月（dashboard.vue L49-55 recentMonths）：纯年月数值运算不引 Date，
     * 避免时区跨月漂移；空数据月轴不丢（空态不塌陷）。
     */
    public static List<String> recentMonths(int n, String month) {
        int base = Integer.parseInt(month.substring(0, 4)) * 12 + Integer.parseInt(month.substring(5, 7)) - 1;
        List<String> rows = new ArrayList<>(n);
        for (int i = 0; i < n; i += 1) {
            int t = base - (n - 1 - i);
            rows.add(Math.floorDiv(t, 12) + "-" + String.format("%02d", (t % 12) + 1));
        }
        return rows;
    }

    /**
     * 入离职趋势（dashboard.vue L186-192）：入职按 entryDate 落月（含其后离职者，
     * 入职是历史事实）、离职按 left+leaveDate 落月，与 turnoverRate 分子同口径。
     */
    public static List<FlowPoint> flowTrend(FlowArgs args) {
        List<FlowPoint> rows = new ArrayList<>();
        for (String m : args.months()) {
            int hired = 0;
            int left = 0;
            for (HrEmployeeView e : args.employees()) {
                if (e.getEntryDate() != null && YearMonth.from(e.getEntryDate()).toString().equals(m)) {
                    hired += 1;
                }
                if (STATUS_LEFT.equals(e.getEmpStatus()) && e.getLeaveDate() != null
                        && YearMonth.from(e.getLeaveDate()).toString().equals(m)) {
                    left += 1;
                }
            }
            rows.add(new FlowPoint(m, hired, left));
        }
        return rows;
    }

    /**
     * 合同/证照到期预警引用（logic.ts L156-183 buildReminders 的 contract/certificate
     * 分支逐字移植——alertCount 只消费这两 kind 的 id/kind，员工侧生日/周年/转正分支
     * 不进计数不移植）。id 纳入源单据 id（R18：contract-${id}/certificate-${id}，
     * 同一员工多份合同/证照同日到期不碰撞）；仅 expiring 计入（contractAlertState L38：
     * diff<0 已过期是 expired 不计、diff>aheadDays 是 normal 不计）。
     * 窗口定值 30 天由调用方给定（驾驶舱全局概览，不随提醒中心页内配置漂移）。
     */
    public static List<ReminderRef> reminderAlerts(AlertArgs args) {
        List<ReminderRef> out = new ArrayList<>();
        for (HrContract c : args.contracts()) {
            if (!"active".equals(c.getContractStatus()) && !"expiring".equals(c.getContractStatus())) {
                continue;
            }
            if (c.getEndDate() != null && expiring(c.getEndDate(), args.now(), args.aheadDays())) {
                out.add(new ReminderRef("contract-" + c.getId(), "contract"));
            }
        }
        for (HrCertificate ct : args.certificates()) {
            if (ct.getExpireDate() == null) {
                continue;
            }
            if (expiring(ct.getExpireDate(), args.now(), args.aheadDays())) {
                out.add(new ReminderRef("certificate-" + ct.getId(), "certificate"));
            }
        }
        return out;
    }

    /** contractAlertState==='expiring' 判定（logic.ts L38-43）：0≤dayDiff≤aheadDays */
    private static boolean expiring(LocalDate endDate, LocalDate now, int aheadDays) {
        long diff = ChronoUnit.DAYS.between(now, endDate);
        return diff >= 0 && diff <= aheadDays;
    }
}
