package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.service.AttendanceAggregateService;
import org.flowengine.hr.application.attendance.support.AttendanceRules;
import org.flowengine.hr.application.attendance.support.AttendanceRules.MonthlyAggregate;
import org.flowengine.hr.application.attendance.support.AttendanceRules.RequestDoc;
import org.flowengine.hr.application.attendance.support.AttendanceShiftResolver;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.entity.HrPunchRecord;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrAttRequestRepository;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceDailyRepository;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.flowengine.hr.domain.attendance.repository.HrPunchRecordRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 考勤聚合服务实现（前端 attendance-effects.ts L368-522 recalcDaily 引擎 + L524-589 refreshMonthly
 * 逐字口径移植，store 查询换仓储等价）。20261117-chenweihua：
 * 日判定 judgeDay（L427-493）：首末卡对称二次判断（T2 交接反例修正）+ 同时刻打卡去重（T9 Minor-3）
 * + 单卡中点启发式（局限照前端注释：中点附近单卡判定可能失真，补卡重算消除 TC-ATT-08）；
 * 覆盖小时 coveredHours（L396-418）：同人同日重叠单据先合并区间取并集再逐段 leaveHours（T9 I1，
 * 防重叠时段重复累计多扣工时）；覆盖优先取 leave，迟到早退并存取 late（分钟列两者都保留）。
 * 工时=班次窗口小时（扣午休），迟到/早退另计分钟不减工时；跨天班次窗口恒 0（T4 Minor-5）。
 * holidays 缺省空数组（演示态无法定节假日日历，后台日历接入预留）。
 *
 * <p>日汇总 upsert by (userId,workDate) 保留行 id（R39，审查 Issue5 承接）：selectByUserDate 存在则
 * update 否则 insert。写侧并发窗口防御（20261117-chenweihua B1-T6）：V20261117_06 补部分唯一索引
 * uk_hr_att_daily_user_date (user_id,work_date) WHERE del_flag='0'——两事务同时重算同人同日时
 * 后到插入撞唯一冲突整体回滚；服务层 upsert 保留作双保险（先查后写命中即原位更新），
 * selectByUserDate 的 id 倒序 tie-breaker 保留作确定性防御。索引未落地环境/存量数据仍可能有
 * 同 workDate 孤行，不得假设孤行不存在——读侧自行去重（见下月报刷新）。
 *
 * <p>月报刷新：在职员工（regular/probation）×aggregateDaily(该人该月日汇总)，overtimeHours 从
 * 已生效加班单据按 payHours 回填（aggregateDaily 恒 0，T2 交接）；锁定行跳过（TC-ATT-09）；
 * 无日汇总且无既有月报不臆造零行；upsert 保留行 id。派生投影不写变更台账（留痕在源头写入）。
 * 月报读侧按 workDate 去重保留最新行（最大 id），孤行不被消费（B1-T5 修复轮 R1 Important-1：
 * 防孤行翻倍 shouldDays/actualDays/leaveHours 放大 P2 薪酬输入后被 lock 冻结）。
 */
@Service("attendanceAggregateService")
@RequiredArgsConstructor
public class AttendanceAggregateServiceImpl implements AttendanceAggregateService {

    private final HrAttendanceDailyRepository dailyRepository;
    private final HrAttendanceMonthlyRepository monthlyRepository;
    private final HrPunchRecordRepository punchRecordRepository;
    private final HrAttRequestRepository attRequestRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;
    private final AttendanceShiftResolver shiftResolver;

    private static final String FLAG_OFF = "0";
    /** sys_user.status 正常（在职账号；离职生效停账号后不再产生月报义务） */
    private static final String STATUS_NORMAL = "0";
    private static final String DOC_EFFECTED = "effected";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern MONTH = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");
    /** 覆盖日汇总的生效单据类型（前端 L391 COVER_KINDS） */
    private static final List<String> COVER_KINDS = List.of("leave", "businessTrip", "outing");

    /** judgeDay 结果载体（前端 DailyJudge 接口投影） */
    private record DayJudge(String status, double workHours, int lateMinutes, int earlyMinutes) {
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrAttendanceDaily recalcDaily(Long userId, LocalDate date) {
        if (userId == null || date == null) {
            throw new ServiceException("userId/date 不能为空");
        }
        // 前端 L503：员工不存在静默跳过（不抛错——生效联动批量重算不被单人缺失阻断）
        if (employeeProjectionRepository.selectEmployeeByUserId(userId) == null) {
            return null;
        }
        String dateStr = date.toString();
        // 锁定门禁（前端 L505 静默跳过；后端按 T5 需求说明显式拒绝）：锁定后日数据不得再变动，
        // 否则解锁重算会与已锁定月报口径漂移（TC-ATT-09）
        HrAttendanceMonthly monthly = monthlyRepository.selectByUserMonth(userId, dateStr.substring(0, 7));
        if (monthly != null && Boolean.TRUE.equals(monthly.getLocked())) {
            throw new ServiceException("该员工当月月报已锁定，禁止重算日汇总");
        }
        HrShift shift = shiftResolver.resolveShift(userId, dateStr);
        if (shift == null) {
            return null;
        }
        // 周末=休息（前端 L509-512：dayKindOf holidays 缺省空，与种子 isRest 同口径）
        DayJudge fields = AttendanceRules.RESTDAY.equals(AttendanceRules.dayKindOf(dateStr, List.of()))
                ? new DayJudge("rest", 0, 0, 0)
                : judgeDay(userId, dateStr, shift);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrAttendanceDaily existing = dailyRepository.selectByUserDate(userId, date);
        if (existing != null) {
            // 原位替换保留行 id（R39）：重复重算不产生第二行，下游引用不漂移；
            // 并发双插窗口见类头注释（tie-breaker 保证后续重算恒落最新行）
            existing.setShiftId(shift.getId());
            existing.setStatus(fields.status());
            existing.setWorkHours(BigDecimal.valueOf(fields.workHours()));
            existing.setLateMinutes(fields.lateMinutes());
            existing.setEarlyMinutes(fields.earlyMinutes());
            existing.setUpdateBy(operator);
            existing.setUpdateTime(now);
            requireSaved(dailyRepository.updateById(existing));
            return existing;
        }
        HrAttendanceDaily row = new HrAttendanceDaily();
        row.setUserId(userId);
        row.setWorkDate(date);
        row.setShiftId(shift.getId());
        row.setStatus(fields.status());
        row.setWorkHours(BigDecimal.valueOf(fields.workHours()));
        row.setLateMinutes(fields.lateMinutes());
        row.setEarlyMinutes(fields.earlyMinutes());
        row.setDelFlag(FLAG_OFF);
        row.setRevision(0);
        row.setCreateBy(operator);
        row.setCreateTime(now);
        row.setUpdateBy(operator);
        row.setUpdateTime(now);
        dailyRepository.insert(row);
        return row;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String refreshMonthly(String month) {
        if (month == null || !MONTH.matcher(month).matches()) {
            throw new ServiceException("月份须为 YYYY-MM 格式");
        }
        YearMonth ym = YearMonth.parse(month);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        int refreshed = 0;
        int skipped = 0;
        // 在职员工全量（前端 hdb.employees.forEach 同口径）：投影分页逐页取尽（status='0' 在职账号，
        // empStatus regular/probation 过滤——离职/退休不产生月报义务）
        int pageNum = 1;
        while (true) {
            PageResult<HrEmployeeView> page = employeeProjectionRepository
                    .selectEmployeePage(pageNum, HrPages.MAX_PAGE_SIZE, null, null, STATUS_NORMAL);
            List<HrEmployeeView> rows = page.getRows();
            for (HrEmployeeView emp : rows) {
                if (!"regular".equals(emp.getEmpStatus()) && !"probation".equals(emp.getEmpStatus())) {
                    continue;
                }
                HrAttendanceMonthly existing = monthlyRepository.selectByUserMonth(emp.getUserId(), month);
                if (existing != null && Boolean.TRUE.equals(existing.getLocked())) {
                    skipped += 1;
                    continue;
                }
                List<HrAttendanceDaily> dailyRows = dailyRepository.selectByUserDateRange(emp.getUserId(), from, to);
                // 无日汇总且无既有月报不臆造零行；既有行无日汇总重算归零（日汇总是唯一输入，前端 L567 口径）
                if (dailyRows.isEmpty() && existing == null) {
                    continue;
                }
                // 孤行防御（B1-T5 修复轮 R1 Important-1）：查询按 workDate,id 升序，LinkedHashMap
                // 同键覆盖即保留最大 id 最新行——并发双插/存量孤行不被月报消费，防薪酬输入翻倍
                Map<LocalDate, HrAttendanceDaily> latestByDate = new LinkedHashMap<>();
                for (HrAttendanceDaily dailyRow : dailyRows) {
                    latestByDate.put(dailyRow.getWorkDate(), dailyRow);
                }
                MonthlyAggregate agg = AttendanceRules.aggregateDaily(new ArrayList<>(latestByDate.values()));
                double overtimeHours = overtimePayHoursOf(emp.getUserId(), month);
                if (existing != null) {
                    applyAggregate(existing, agg, overtimeHours);
                    existing.setUpdateBy(operator);
                    existing.setUpdateTime(now);
                    requireSaved(monthlyRepository.updateById(existing));
                } else {
                    HrAttendanceMonthly row = new HrAttendanceMonthly();
                    row.setUserId(emp.getUserId());
                    row.setMonth(month);
                    applyAggregate(row, agg, overtimeHours);
                    row.setLocked(false);
                    row.setLockedBy("");
                    row.setDelFlag(FLAG_OFF);
                    row.setRevision(0);
                    row.setCreateBy(operator);
                    row.setCreateTime(now);
                    row.setUpdateBy(operator);
                    row.setUpdateTime(now);
                    monthlyRepository.insert(row);
                }
                refreshed += 1;
            }
            if (rows.isEmpty() || (long) pageNum * HrPages.MAX_PAGE_SIZE >= page.getTotal()) {
                break;
            }
            pageNum += 1;
        }
        return skipped > 0
                ? "已刷新 " + refreshed + " 人月报，跳过锁定 " + skipped + " 人"
                : "已刷新 " + refreshed + " 人月报";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void backfillOvertimeHours(Long userId, String month) {
        if (userId == null || month == null) {
            return;
        }
        HrAttendanceMonthly row = monthlyRepository.selectByUserMonth(userId, month);
        // 无月报行不臆造（refreshMonthly 时创建）；锁定行跳过（生效入口门禁已先拒绝，此处防御）
        if (row == null || Boolean.TRUE.equals(row.getLocked())) {
            return;
        }
        row.setOvertimeHours(BigDecimal.valueOf(overtimePayHoursOf(userId, month)));
        row.setUpdateBy(HrAudit.userIdStr());
        row.setUpdateTime(LocalDateTime.now());
        requireSaved(monthlyRepository.updateById(row));
    }

    /**
     * 工作日判定（前端 L427-493 judgeDay 逐字口径）：首末卡 → 请假覆盖 → 缺卡/旷工。
     * 首卡只取 late、末卡只取 early；首卡晚于中点/末卡早于中点走对称二次判断（T2 交接反例修正）。
     */
    private DayJudge judgeDay(Long userId, String dateStr, HrShift shift) {
        LocalDate date = LocalDate.parse(dateStr);
        List<HrPunchRecord> sorted = punchRecordRepository.selectByUserDateRange(
                userId, date.atStartOfDay(), date.atTime(23, 59, 59));
        // 同时刻去重（T9 Minor-3）：重复导入的同时刻两条记录不得当作首末卡配对（实为单卡缺卡）
        List<LocalDateTime> punches = new ArrayList<>();
        for (HrPunchRecord p : sorted) {
            if (p.getPunchTime() != null
                    && (punches.isEmpty() || !punches.get(punches.size() - 1).equals(p.getPunchTime()))) {
                punches.add(p.getPunchTime());
            }
        }
        int start = toMinutes(shift.getWorkStart());
        int end = toMinutes(shift.getWorkEnd());
        double mid = (start + end) / 2.0;
        int grace = Math.max(nz(shift.getFlexMinutes()), nz(shift.getLateThreshold()));
        // 工时取标准班次窗口小时（扣午休）：迟到/早退另计分钟列与月报次数，不减工时；跨天班次恒 0
        double windowHours = AttendanceRules.leaveHours(
                dateStr + " " + shift.getWorkStart(), dateStr + " " + shift.getWorkEnd(), shift, List.of());
        int late = 0;
        int early = 0;
        double workHours = 0;
        if (punches.size() >= 2) {
            LocalDateTime first = punches.get(0);
            LocalDateTime last = punches.get(punches.size() - 1);
            int firstMin = first.getHour() * 60 + first.getMinute();
            int lastMin = last.getHour() * 60 + last.getMinute();
            if (firstMin <= mid) {
                late = AttendanceRules.judgePunch(shift, fmt(first), dateStr).late();
            } else {
                // 首卡晚于中点：judgePunch 落入早退分支产 late=0，按上班时刻+宽限直接算迟到
                int diff = firstMin - start;
                late = diff > grace ? diff : 0;
            }
            if (lastMin <= mid) {
                // 末卡早于中点：不依赖 judgePunch 的 late 分支，按 workEnd−earlyThreshold 直接算早退
                int diff = end - lastMin;
                early = diff > nz(shift.getEarlyThreshold()) ? diff : 0;
            } else {
                early = AttendanceRules.judgePunch(shift, fmt(last), dateStr).early();
            }
            workHours = windowHours;
        } else if (punches.size() == 1) {
            // 单卡日按中点分上/下班（局限照前端 L467-468：中点附近单卡判定可能失真，补卡重算消除）
            AttendanceRules.PunchJudge j = AttendanceRules.judgePunch(shift, fmt(punches.get(0)), dateStr);
            late = j.late();
            early = j.early();
        }
        double covered = coveredHours(userId, dateStr, shift);
        String status;
        if (covered > 0) {
            status = "leave";
            // 请假日工时=班次窗口−覆盖小时（半天假 4h 覆盖 → 工时 4，与 aggregateDaily 的 8−workHours 对账）
            workHours = round2(Math.max(0, windowHours - covered));
        } else if (punches.isEmpty()) {
            // 全旷工：无卡且无已生效请假/出差/外出覆盖
            status = "absent";
        } else if (punches.size() == 1) {
            // 缺卡不计旷工（补卡后可消除，TC-ATT-08）；工时 0 与种子口径一致
            status = "missing";
        } else if (late > 0) {
            status = "late";
        } else if (early > 0) {
            status = "early";
        } else {
            status = "normal";
        }
        return new DayJudge(status, workHours, late, early);
    }

    /**
     * 已生效请假/出差/外出对当日工作窗口的覆盖小时（前端 L396-418 coveredHours）：
     * 单据区间∩当日逐日交集，重叠区间先排序合并取并集再逐段 leaveHours（T9 I1，防重复累计）。
     * 最小单位取整是余额扣减口径（单据层），日汇总反映实际覆盖取原始交集不取整。
     */
    private double coveredHours(Long userId, String dateStr, HrShift shift) {
        List<long[]> spans = new ArrayList<>();
        String dayStart = dateStr + " 00:00:00";
        String dayEnd = dateStr + " 23:59:59";
        for (HrAttRequest r : attRequestRepository.selectByUserKindStatus(userId, null, DOC_EFFECTED)) {
            if (!COVER_KINDS.contains(r.getKind()) || r.getStartTime() == null || r.getEndTime() == null) {
                continue;
            }
            String s = fmt(r.getStartTime());
            String e = fmt(r.getEndTime());
            String cs = s.compareTo(dayStart) > 0 ? s : dayStart;
            String ce = e.compareTo(dayEnd) < 0 ? e : dayEnd;
            if (ce.compareTo(cs) > 0) {
                spans.add(new long[]{ts(cs), ts(ce)});
            }
        }
        // 按起点排序后线性合并重叠/相接区间（s.start<=last.end），并集逐段计小时
        spans.sort(Comparator.comparingLong(a -> a[0]));
        List<long[]> merged = new ArrayList<>();
        for (long[] s : spans) {
            long[] last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last != null && s[0] <= last[1]) {
                last[1] = Math.max(last[1], s[1]);
            } else {
                merged.add(new long[]{s[0], s[1]});
            }
        }
        double total = 0;
        for (long[] s : merged) {
            total += AttendanceRules.leaveHours(datetimeOf(s[0]), datetimeOf(s[1]), shift, List.of());
        }
        return round2(total);
    }

    /**
     * 加班计薪回填（前端 L530-540 overtimePayHoursOf）：已生效加班单据按 payHours 口径汇总
     * （overtimeConvert 与 effectOvertime 同口径：工作日 1.5/休息日 2 或调休/法定 3，holidays 缺省空）；
     * 休息日调休单 payHours=0 不计薪；跨月单归属起始月。
     */
    private double overtimePayHoursOf(Long userId, String month) {
        double total = 0;
        for (HrAttRequest r : attRequestRepository.selectByUserKindStatus(userId, "overtime", DOC_EFFECTED)) {
            String start = fmt(r.getStartTime());
            if (start == null || !start.substring(0, 7).equals(month)) {
                continue;
            }
            double hours = AttendanceRules.requestHours(viewOf(r), null, null, List.of());
            String dayKind = AttendanceRules.dayKindOf(start.substring(0, 10), List.of());
            boolean toComp = Boolean.TRUE.equals(r.getCompensatory()) && AttendanceRules.RESTDAY.equals(dayKind);
            total += AttendanceRules.overtimeConvert(hours, dayKind, toComp).payHours();
        }
        return round2(total);
    }

    private void applyAggregate(HrAttendanceMonthly row, MonthlyAggregate agg, double overtimeHours) {
        row.setShouldDays(BigDecimal.valueOf(agg.shouldDays()));
        row.setActualDays(BigDecimal.valueOf(agg.actualDays()));
        row.setLateCount(agg.lateCount());
        row.setEarlyCount(agg.earlyCount());
        row.setAbsentCount(agg.absentCount());
        row.setLeaveHours(BigDecimal.valueOf(agg.leaveHours()));
        row.setOvertimeHours(BigDecimal.valueOf(overtimeHours));
    }

    /** 单据 → 纯规则视图（时长计算只消费 kind/startTime/endTime，附件/事由不参与） */
    private RequestDoc viewOf(HrAttRequest r) {
        return new RequestDoc(r.getKind(), fmt(r.getStartTime()), fmt(r.getEndTime()), r.getReason(), false);
    }

    private void requireSaved(int updated) {
        if (updated == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    /** LocalDateTime → 'yyyy-MM-dd HH:mm:ss'（规则层入参格式）；null 返回 null */
    private static String fmt(LocalDateTime datetime) {
        return datetime == null ? null : datetime.format(DATETIME);
    }

    /** 'yyyy-MM-dd HH:mm:ss' → UTC  epoch 秒（前端 tsOf 毫秒口径，秒粒度等价——打卡/单据均秒级） */
    private static long ts(String datetime) {
        return LocalDateTime.parse(datetime, DATETIME).toEpochSecond(ZoneOffset.UTC);
    }

    /** UTC epoch 秒 → 'yyyy-MM-dd HH:mm:ss'（ts 逆运算，喂回 leaveHours 保持同根因 UTC 口径） */
    private static String datetimeOf(long epochSecond) {
        return LocalDateTime.ofEpochSecond(epochSecond, 0, ZoneOffset.UTC).format(DATETIME);
    }

    /** HH:mm → 当日分钟数（规则层 toMinutes 未导出，同口径自建） */
    private static int toMinutes(String clock) {
        return Integer.parseInt(clock.substring(0, 2)) * 60 + Integer.parseInt(clock.substring(3, 5));
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    private static double round2(double n) {
        return Math.round(n * 100) / 100.0;
    }
}
