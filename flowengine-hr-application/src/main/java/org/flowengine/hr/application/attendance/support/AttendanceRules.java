package org.flowengine.hr.application.attendance.support;

import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.entity.HrShift;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 考勤纯规则层（静态无状态，禁引 store/仓储/Spring 依赖）。
 * 20261117-chenweihua：逐字移植前端语义真源——
 * D:\dev\oa-web\src\views\hr\demo\logic-attendance.ts（judgePunch/leaveHours/overtimeConvert/
 * annualQuotaBySeniority/deductBalance/settleAnnual/aggregateDaily + 常量与日期助手）
 * 与 attendance-effects.ts 纯函数段（dayKindOf/overtimeRateOf/requestHours/requestModelError/normalizeDatetime）。
 *
 * <p>口径：日期运算全 UTC（logic-attendance.ts L3 注释同根因——本地 getter 在负偏移时区会跨日）；
 * 余额账本以「天」为统一单位、8 小时折算 1 天（DTO 冻结口径），入参 hours 一律 /8 对账。
 *
 * <p>与前端签名的差异（需求说明口径：涉 store 查询不移植，服务层用仓储实现等价查询）：
 * requestHours/requestModelError 前端内部经 shiftOfUser/balanceOf/hdb.employees/hdb.leaveTypes 查 store，
 * 此处把查询结果抬升为入参（HrShift/HrLeaveType/employeeExists/hasAttachments 由服务层解析后注入），
 * 判定逻辑逐字不变。normalizeDatetime 虽在需求说明「不移植」清单中列出，但其本体是纯正则+UTC 历法校验
 * （attendance-effects.ts L53-61，不涉 store），且为 requestHours/requestModelError 的前置依赖，故一并移植。
 */
public final class AttendanceRules {

    private AttendanceRules() {
    }

    /** 8 小时折算 1 天（logic-attendance.ts L7 HOURS_PER_DAY） */
    public static final double HOURS_PER_DAY = 8;
    /** 一日毫秒数（logic-attendance.ts L8 DAY_MS） */
    private static final long DAY_MS = 86400000L;
    /** 一分钟毫秒数（logic-attendance.ts L9 MIN_MS） */
    private static final long MIN_MS = 60000L;
    /** 浮点容差（logic-attendance.ts L108：1e-9 吸收浮点噪声防恰足额被误拒） */
    private static final double EPS = 1e-9;

    /** datetime 格式（attendance-effects.ts L35 DATETIME，秒可选） */
    private static final Pattern DATETIME =
            Pattern.compile("^(\\d{4})-(\\d{2})-(\\d{2}) ([01]\\d|2[0-3]):[0-5]\\d(?::[0-5]\\d)?$");
    /** date 格式（attendance-effects.ts L36 DATE） */
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    /** 日类别（attendance-effects.ts L73 DayKind） */
    public static final String WORKDAY = "workday";
    public static final String RESTDAY = "restday";
    public static final String HOLIDAY = "holiday";

    // ===== 结果载体（前端返回对象字面量的 Java 投影，不可变） =====

    /** judgePunch 返回 {late, early}（分钟，logic-attendance.ts L37） */
    public record PunchJudge(int late, int early) {
    }

    /** overtimeConvert 返回 {payHours, compHours}（logic-attendance.ts L87） */
    public record OvertimeSplit(double payHours, double compHours) {
    }

    /** deductBalance 返回 {ok, msg}（logic-attendance.ts L104） */
    public record CheckResult(boolean ok, String msg) {
    }

    /**
     * aggregateDaily 返回 MonthlyAggregate（logic-attendance.ts L124-127：
     * Omit&lt;HrAttendanceMonthly, 'id'|'userId'|'month'|'locked'|'lockedBy'|'lockedTime'&gt;）。
     */
    public record MonthlyAggregate(int shouldDays, double actualDays, int lateCount, int earlyCount,
                                   int absentCount, double leaveHours, double overtimeHours) {
    }

    /**
     * requestHours/requestModelError 的单据视图（HrAttRequest 中纯规则消费的字段投影）。
     * startTime/endTime 为 'YYYY-MM-DD HH:mm[:ss]' 字符串（与前端 doc 字段同格式）；
     * hasAttachments 对应前端 doc.attachments.length &gt; 0（附件 JSON 由服务层解析后注入）。
     */
    public record RequestDoc(String kind, String startTime, String endTime, String reason, boolean hasAttachments) {
    }

    // ===== 日期助手（私有静态，全 UTC 口径防时区分叉） =====

    /** HH:mm → 当日分钟数（logic-attendance.ts L11-13 toMinutes） */
    private static int toMinutes(String clock) {
        return Integer.parseInt(clock.substring(0, 2)) * 60 + Integer.parseInt(clock.substring(3, 5));
    }

    /** 两位小数四舍五入（logic-attendance.ts L14-16 round2；Math.round 半值向 +∞ 取整与 JS 同口径） */
    private static double round2(double n) {
        return Math.round(n * 100) / 100.0;
    }

    /**
     * 'YYYY-MM-DD' → UTC 当日零点毫秒（logic-attendance.ts L17-19 dayStartUtc）。
     * Date.UTC 对溢出月/日做进位归一（2026-02-30 → 03-02），此处以 LocalDate 年首+月偏移+日偏移
     * 同序归一复现；合法日期两者恒等。年份 0-99 时 Date.UTC 会 +1900，人事数据四位年份 ≥1000 不涉。
     */
    private static long dayStartUtc(String date) {
        int y = Integer.parseInt(date.substring(0, 4));
        int m = Integer.parseInt(date.substring(5, 7));
        int d = Integer.parseInt(date.substring(8, 10));
        return LocalDate.of(y, 1, 1).plusMonths(m - 1L).plusDays(d - 1L).toEpochDay() * DAY_MS;
    }

    /**
     * 'YYYY-MM-DD HH:mm[:ss]' → UTC 毫秒，秒参与时长计算（logic-attendance.ts L21-27 tsOf；
     * 秒缺省 0 与前端 Number(slice(17,19) || 0) 同口径）。
     */
    private static long tsOf(String datetime) {
        long seconds = datetime.length() >= 19 ? Long.parseLong(datetime.substring(17, 19)) : 0L;
        return dayStartUtc(datetime.substring(0, 10)) + toMinutes(datetime.substring(11, 16)) * MIN_MS + seconds * 1000;
    }

    /** 周末/节假日判定（logic-attendance.ts L28-31 isRestDay：UTC 周日=0/周六=6 或节假日表命中） */
    private static boolean isRestDay(String date, List<String> holidays) {
        int dow = LocalDate.ofEpochDay(Math.floorDiv(dayStartUtc(date), DAY_MS)).getDayOfWeek().getValue() % 7;
        return dow == 0 || dow == 6 || (holidays != null && holidays.contains(date));
    }

    /** Integer 空值兜底 0（DB 列 NOT NULL DEFAULT 0；防部分构造实体 NPE，不改判定口径） */
    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    /** BigDecimal 空值兜底 0（DB 列 NOT NULL DEFAULT 0） */
    private static double nz(BigDecimal v) {
        return v == null ? 0 : v.doubleValue();
    }

    /** 中文提示里的天数展示：round2 后去尾零（JS 模板串数字 5/0.5 不带 .0，对齐前端文案） */
    private static String fmt(double n) {
        return BigDecimal.valueOf(round2(n)).stripTrailingZeros().toPlainString();
    }

    /**
     * datetime 归一化（attendance-effects.ts L53-61 normalizeDatetime）：
     * 秒可选补 :00（种子秒级口径）；历法不存在的日期（2026-02-30）按 UTC 往返校验拦截，返回空串。
     */
    public static String normalizeDatetime(String raw) {
        String v = raw == null ? "" : raw.trim();
        Matcher m = DATETIME.matcher(v);
        if (!m.matches()) {
            return "";
        }
        int y = Integer.parseInt(m.group(1));
        int mo = Integer.parseInt(m.group(2));
        int d = Integer.parseInt(m.group(3));
        try {
            LocalDate.of(y, mo, d);
        } catch (Exception e) {
            return "";
        }
        return v.length() == 16 ? v + ":00" : v;
    }

    // ===== 纯规则 11 函数 =====

    /**
     * 单卡判定（logic-attendance.ts L37-50 judgePunch）：一次调用只有一张卡，按班次中点区分上/下班卡，
     * 上班卡只产迟到、下班卡只产早退，避免 09:31 的上班卡被误判「早退 8 小时」。
     * 迟到宽限取 max(flexMinutes, lateThreshold)：弹性班次以弹性为准（TC-ATT-02），
     * 无弹性班次（flex=0）以迟到阈值为准；分钟数按上班时刻起算全量。
     * 纯时刻串（HH:mm[:ss]）锚定到 date；完整时间串自带日期，date 仅作锚定缺省。
     */
    public static PunchJudge judgePunch(HrShift shift, String punchTime, String date) {
        String full = punchTime.length() <= 8 ? date + " " + punchTime : punchTime;
        int punch = toMinutes(full.substring(11, 16));
        int start = toMinutes(shift.getWorkStart());
        int end = toMinutes(shift.getWorkEnd());
        if (punch <= (start + end) / 2.0) {
            int diff = punch - start;
            int grace = Math.max(nz(shift.getFlexMinutes()), nz(shift.getLateThreshold()));
            return new PunchJudge(diff > grace ? diff : 0, 0);
        }
        int diff = end - punch;
        return new PunchJudge(0, diff > nz(shift.getEarlyThreshold()) ? diff : 0);
    }

    /**
     * 请假时长（logic-attendance.ts L56-77 leaveHours，签名冻结 4 参）：逐日取「请假区间 ∩ 班次工作窗口 − 午休重叠」，
     * 周末/节假日整日剔除；最小请假单位（半天/小时）取整是单据层职责（requestHours），此处返回原始小时。
     * 跨天班次（workEnd&lt;workStart）恒 0（T4 审查 Minor-5 冻结口径）。
     * DB break_start/break_end 可空（schema V20261117_04）：空视为无午休（零宽窗口），前端 DTO 恒有值不涉此分支。
     */
    public static double leaveHours(String start, String end, HrShift shift, List<String> holidays) {
        long startTs = tsOf(start);
        long endTs = tsOf(end);
        if (endTs <= startTs) {
            return 0;
        }
        long workStart = toMinutes(shift.getWorkStart()) * MIN_MS;
        long workEnd = toMinutes(shift.getWorkEnd()) * MIN_MS;
        String breakStartRaw = shift.getBreakStart();
        String breakEndRaw = shift.getBreakEnd();
        boolean hasBreak = breakStartRaw != null && !breakStartRaw.isBlank() && breakEndRaw != null && !breakEndRaw.isBlank();
        long breakStart = hasBreak ? toMinutes(breakStartRaw) * MIN_MS : 0;
        long breakEnd = hasBreak ? toMinutes(breakEndRaw) * MIN_MS : 0;
        double minutes = 0;
        for (long day = dayStartUtc(start.substring(0, 10)); day <= endTs; day += DAY_MS) {
            String date = LocalDate.ofEpochDay(Math.floorDiv(day, DAY_MS)).toString();
            if (!isRestDay(date, holidays)) {
                long s = Math.max(startTs, day + workStart);
                long e = Math.min(endTs, day + workEnd);
                if (e > s) {
                    long breakOverlap = Math.max(0, Math.min(e, day + breakEnd) - Math.max(s, day + breakStart));
                    minutes += (e - s - breakOverlap) / (double) MIN_MS;
                }
            }
        }
        return round2(minutes / 60);
    }

    /**
     * 加班折算（logic-attendance.ts L79-91 overtimeConvert）：倍率工作日 1.5/休息日 2/法定假 3；
     * 调休仅休息日可选且按实际时长 1:1 入账（劳动法 §44：休息日可安排补休替代 2 倍工资）；
     * 法定假 3 倍工资不得以调休替代，toComp 在 holiday/workday 下忽略，防止单据层开关误配漏薪。
     * dayKind 非法时前端产 NaN（无意义），此处 fail-fast 抛参数异常（调用方 dayKind 恒来自 dayKindOf）。
     */
    public static OvertimeSplit overtimeConvert(double hours, String dayKind, boolean toComp) {
        double h = Math.max(0, hours);
        if (RESTDAY.equals(dayKind) && toComp) {
            return new OvertimeSplit(0, round2(h));
        }
        return new OvertimeSplit(round2(h * overtimeRateOf(dayKind)), 0);
    }

    /**
     * 法定累计工作年限阶梯（logic-attendance.ts L94-99 annualQuotaBySeniority，FR-ATT-05）：
     * &lt;1 不发放；1-10 → 5；10-20 → 10；≥20 → 15（天）。
     */
    public static int annualQuotaBySeniority(double cumulativeYears) {
        if (cumulativeYears < 1) {
            return 0;
        }
        if (cumulativeYears < 10) {
            return 5;
        }
        if (cumulativeYears < 20) {
            return 10;
        }
        return 15;
    }

    /**
     * 余额扣减校验（logic-attendance.ts L104-112 deductBalance）：纯函数只校验不写入
     * （调用方负责 used/frozen 落账，冻结→扣减闭环 T5）；frozen 是审批中预留同样占用额度，
     * 否则两笔在途单据会超扣（TC-ATT-05/06）。入参 hours 为小时、账本为天，按 8h=1 天折算对账；
     * 1e-9 容差吸收浮点噪声防恰足额被误拒。
     */
    public static CheckResult deductBalance(HrLeaveBalance balance, double hours) {
        if (hours <= 0) {
            return new CheckResult(false, "请假时长必须大于 0");
        }
        double need = hours / HOURS_PER_DAY;
        double remain = nz(balance.getQuota()) - nz(balance.getUsed()) - nz(balance.getFrozen());
        if (need > remain + EPS) {
            return new CheckResult(false, "余额不足：剩余 " + fmt(remain) + " 天，本次需 " + fmt(need) + " 天");
        }
        return new CheckResult(true, "");
    }

    /**
     * 离职折算（logic-attendance.ts L117-122 settleAnnual，TC-ATT-12）：quota×(当年已过天数/365)−used，
     * 向下取整半天（0.5 步长）。已过天数含离职当日（第 N 天）；分母固定 365 为计划冻结口径。
     * 已用超折算额钳到 0 不倒扣：《企业职工带薪年休假实施办法》§12 已安排年假多于折算应休天数的不再扣回。
     */
    public static double settleAnnual(HrLeaveBalance balance, String lastWorkDate) {
        int year = Integer.parseInt(lastWorkDate.substring(0, 4));
        // 年份补零四位（20261117-chenweihua R1 Minor-2）：dayStartUtc 按 substring(0,4) 定宽取年，非四位串会错位
        long passedDays = (dayStartUtc(lastWorkDate) - dayStartUtc(String.format("%04d-01-01", year))) / DAY_MS + 1;
        double prorated = nz(balance.getQuota()) * (passedDays / 365.0) - nz(balance.getUsed());
        return Math.max(0, Math.floor(prorated * 2) / 2);
    }

    /**
     * 月报聚合（logic-attendance.ts L133-155 aggregateDaily）：应出勤剔除 rest 日；实出勤按工时/8 折天
     * （半天假 workHours=4 → 0.5 天，与种子月报 actualDays=shouldDays−leaveHours/8 同口径）；
     * 请假日时长=8−当日工时（半天假计 4h）。missing（缺卡）不计旷工——补卡后可消除（TC-ATT-08），
     * 与 absent 分开计数。overtimeHours 恒 0：日汇总 DTO 无加班字段，加班时长由单据聚合回填（T5），此处不臆造。
     */
    public static MonthlyAggregate aggregateDaily(List<HrAttendanceDaily> rows) {
        int shouldDays = 0;
        double actualDays = 0;
        int lateCount = 0;
        int earlyCount = 0;
        int absentCount = 0;
        double leaveHours = 0;
        if (rows != null) {
            for (HrAttendanceDaily r : rows) {
                if ("rest".equals(r.getStatus())) {
                    continue;
                }
                shouldDays += 1;
                actualDays += nz(r.getWorkHours()) / HOURS_PER_DAY;
                if ("late".equals(r.getStatus())) {
                    lateCount += 1;
                }
                if ("early".equals(r.getStatus())) {
                    earlyCount += 1;
                }
                if ("absent".equals(r.getStatus())) {
                    absentCount += 1;
                }
                if ("leave".equals(r.getStatus())) {
                    leaveHours += HOURS_PER_DAY - nz(r.getWorkHours());
                }
            }
        }
        return new MonthlyAggregate(shouldDays, round2(actualDays), lateCount, earlyCount, absentCount,
                round2(leaveHours), 0);
    }

    /**
     * 日类别（attendance-effects.ts L74-79 dayKindOf）：格式非法返回 workday；节假日表命中 holiday；
     * UTC 周日/周六 restday。历法不存在的日期（2026-02-30）前端 new Date(...Z) 产 Invalid Date →
     * getUTCDay()=NaN → workday，此处以严格历法解析失败同归 workday（不走 dayStartUtc 的进位归一）。
     */
    public static String dayKindOf(String date, List<String> holidays) {
        if (date == null || !DATE.matcher(date).matches()) {
            return WORKDAY;
        }
        if (holidays != null && holidays.contains(date)) {
            return HOLIDAY;
        }
        try {
            int dow = LocalDate.parse(date).getDayOfWeek().getValue() % 7;
            return dow == 0 || dow == 6 ? RESTDAY : WORKDAY;
        } catch (DateTimeParseException e) {
            return WORKDAY;
        }
    }

    /** 加班倍率（attendance-effects.ts L80-83 overtimeRateOf：workday 1.5 / restday 2 / holiday 3） */
    public static double overtimeRateOf(String dayKind) {
        return switch (dayKind) {
            case WORKDAY -> 1.5;
            case RESTDAY -> 2;
            case HOLIDAY -> 3;
            default -> throw new IllegalArgumentException("dayKind 非法：" + dayKind);
        };
    }

    /**
     * 时长自动（attendance-effects.ts L91-106 requestHours，TC-ATT-04）：请假/出差/外出走 leaveHours
     * （扣休息时段+周末+节假日）；请假再按假期类型最小单位向上取整（halfDay=4h、hour=1h）；
     * 加班按原始时长不扣休息（加班本就发生在休息时段/下班后）；补卡时长恒 0。
     * 前端内部 shiftOfUser/hdb.leaveTypes 查询抬升为入参：shift/leaveType 由服务层仓储解析注入，
     * shift=null 时返回 0（前端 shift undefined 同口径）；leaveType=null 时单位取 1（前端 ?.minUnit 缺省同口径）。
     * 限制（T4 审查 Minor-5，规则层冻结不改）：跨天班次（workEnd&lt;workStart）leaveHours 恒 0。
     */
    public static double requestHours(RequestDoc doc, HrShift shift, HrLeaveType leaveType, List<String> holidays) {
        if ("punchFix".equals(doc.kind())) {
            return 0;
        }
        if (normalizeDatetime(doc.startTime()).isEmpty() || normalizeDatetime(doc.endTime()).isEmpty()) {
            return 0;
        }
        if ("overtime".equals(doc.kind())) {
            long ms = tsOf(doc.endTime()) - tsOf(doc.startTime());
            return ms > 0 ? round2(ms / 3600000.0) : 0;
        }
        if (shift == null) {
            return 0;
        }
        double raw = leaveHours(doc.startTime(), doc.endTime(), shift, holidays);
        if ("leave".equals(doc.kind())) {
            int unit = leaveType != null && "halfDay".equals(leaveType.getMinUnit()) ? 4 : 1;
            return Math.ceil(raw / unit) * unit;
        }
        return raw;
    }

    /**
     * 单据模型校验（attendance-effects.ts L108-128 requestModelError，提交送审前置门）：
     * 返回错误文案，空串=通过。datetime 格式/员工/类型/事由/证明材料/时长。
     * 前端 hdb.employees/hdb.leaveTypes/attachments.length 查询抬升为入参 employeeExists/leaveType/hasAttachments。
     * 加班分支前端 requestHours(doc) 缺省 holidays=[]——加班时长不扣节假日，holidays 传透等价（不消费该入参）。
     * leave 分支恒以 List.of() 调 requestHours（R1 冻结裁决，对齐前端 effects L125 缺省 []，见分支内注释）。
     */
    public static String requestModelError(RequestDoc doc, boolean employeeExists, HrShift shift,
                                           HrLeaveType leaveType, List<String> holidays) {
        if (!employeeExists) {
            return "员工不存在";
        }
        if (normalizeDatetime(doc.startTime()).isEmpty()) {
            return "punchFix".equals(doc.kind()) ? "补卡时间须为 YYYY-MM-DD HH:mm 格式" : "开始时间须为 YYYY-MM-DD HH:mm 格式";
        }
        if ("punchFix".equals(doc.kind())) {
            return "";
        }
        if (normalizeDatetime(doc.endTime()).isEmpty()) {
            return "结束时间须为 YYYY-MM-DD HH:mm 格式";
        }
        if ("overtime".equals(doc.kind())) {
            if (requestHours(doc, shift, leaveType, holidays) <= 0) {
                return "加班时长须大于 0";
            }
            return "";
        }
        if (tsOf(doc.endTime()) <= tsOf(doc.startTime())) {
            return "结束时间须晚于开始时间";
        }
        if (doc.reason() == null || doc.reason().trim().isEmpty()) {
            return "事由必填";
        }
        if ("leave".equals(doc.kind())) {
            if (leaveType == null) {
                return "假期类型不存在";
            }
            if (Boolean.TRUE.equals(leaveType.getNeedAttachment()) && !doc.hasAttachments()) {
                return "该假期类型须上传证明材料";
            }
            // 20261117-chenweihua（R1 Minor 冻结裁决）：前端 effects L125 requestHours(doc) 缺省 holidays=[]，
            // 此处恒传 List.of() 对齐——防后台日历接入后模型校验与前端分叉（时长落库仍由 requestHours 入参决定）
            if (requestHours(doc, shift, leaveType, List.of()) <= 0) {
                return "请假时长须大于 0（周末/节假日/休息时段不计入）";
            }
        }
        return "";
    }
}
