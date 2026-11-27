package org.flowengine.hr.application.attendance.support;

import org.flowengine.hr.application.attendance.support.AttendanceRules.CheckResult;
import org.flowengine.hr.application.attendance.support.AttendanceRules.MonthlyAggregate;
import org.flowengine.hr.application.attendance.support.AttendanceRules.OvertimeSplit;
import org.flowengine.hr.application.attendance.support.AttendanceRules.PunchJudge;
import org.flowengine.hr.application.attendance.support.AttendanceRules.RequestDoc;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261117-chenweihua：B1-T6 考勤纯规则单测（覆盖清单 #1-#8，静态直调不 mock）。
 * 对拍真源：D:\dev\oa-web\src\views\hr\demo\logic-attendance.ts（judgePunch L37/leaveHours L56/
 * overtimeConvert L83/annualQuotaBySeniority L94/deductBalance L104/settleAnnual L117/aggregateDaily L133）
 * 与 attendance-effects.ts（dayKindOf L74/overtimeRateOf L81/requestHours L91/requestModelError L108/
 * normalizeDatetime L53）。边界钉死：年假阶梯 0.99/1/9.99/10/19.99/20；扣减恰足额 1e-9 容差；
 * 结算含离职当日（+1）与 0.5 步长向下取整与钳 0；§44 法定假/工作日禁转调休。
 */
@Tag("dev")
class AttendanceRulesTest {

    // ===== 共用替身（值可辨识：标准班 09:00-18:00 午休 12:00-13:00，宽限/阈值 10） =====

    private HrShift standardShift() {
        HrShift shift = new HrShift();
        shift.setId(41L);
        shift.setName("标准班");
        shift.setWorkStart("09:00");
        shift.setWorkEnd("18:00");
        shift.setBreakStart("12:00");
        shift.setBreakEnd("13:00");
        shift.setFlexMinutes(0);
        shift.setLateThreshold(10);
        shift.setEarlyThreshold(10);
        return shift;
    }

    private HrLeaveBalance balance(double quota, double used, double frozen) {
        HrLeaveBalance b = new HrLeaveBalance();
        b.setId(51L);
        b.setQuota(BigDecimal.valueOf(quota));
        b.setUsed(BigDecimal.valueOf(used));
        b.setFrozen(BigDecimal.valueOf(frozen));
        return b;
    }

    private HrLeaveType leaveType(String minUnit) {
        HrLeaveType type = new HrLeaveType();
        type.setId(21L);
        type.setName("年假");
        type.setMinUnit(minUnit);
        type.setNeedAttachment(false);
        type.setAnnualQuota(true);
        return type;
    }

    private HrAttendanceDaily daily(String status, double workHours) {
        HrAttendanceDaily row = new HrAttendanceDaily();
        row.setStatus(status);
        row.setWorkHours(BigDecimal.valueOf(workHours));
        return row;
    }

    // ===== #1 annualQuotaBySeniority：法定阶梯边界钉死（FR-ATT-05） =====

    @Test
    void 年假阶梯_不足1年_0天() {
        assertEquals(0, AttendanceRules.annualQuotaBySeniority(0));
        assertEquals(0, AttendanceRules.annualQuotaBySeniority(0.99));
    }

    @Test
    void 年假阶梯_1到10年_5天_上界不含() {
        assertEquals(5, AttendanceRules.annualQuotaBySeniority(1));
        assertEquals(5, AttendanceRules.annualQuotaBySeniority(9.99));
    }

    @Test
    void 年假阶梯_10到20年_10天_上界不含() {
        assertEquals(10, AttendanceRules.annualQuotaBySeniority(10));
        assertEquals(10, AttendanceRules.annualQuotaBySeniority(19.99));
    }

    @Test
    void 年假阶梯_20年及以上_15天() {
        assertEquals(15, AttendanceRules.annualQuotaBySeniority(20));
        assertEquals(15, AttendanceRules.annualQuotaBySeniority(30));
    }

    // ===== #2 deductBalance：恰足额容差 / frozen 占额 / 中文文案 =====

    @Test
    void 扣减_恰足额need等于remain_通过() {
        // quota10 used3 frozen4 → remain3；请 3 天=24h 恰足额（需求说明示例数值按真源 L108 判定为恰足额通过）
        CheckResult r = AttendanceRules.deductBalance(balance(10, 3, 4), 24);
        assertTrue(r.ok());
        assertEquals("", r.msg());
    }

    @Test
    void 扣减_浮点噪声恰足额_1e9容差吸收不误拒() {
        // 0.3-0.1=0.19999999999999998 < need 0.2，裸比较会误拒——EPS 容差钉住
        CheckResult r = AttendanceRules.deductBalance(balance(0.3, 0.1, 0), 1.6);
        assertTrue(r.ok(), "浮点噪声不得误拒恰足额");
    }

    @Test
    void 扣减_超001天_拒绝中文文案逐字() {
        CheckResult r = AttendanceRules.deductBalance(balance(10, 0, 0), 80.08);
        assertFalse(r.ok());
        assertEquals("余额不足：剩余 10 天，本次需 10.01 天", r.msg());
    }

    @Test
    void 扣减_frozen占额_同参数无冻结通过有冻结拒绝() {
        // quota10 used3 frozen4 → remain3；请 3.5 天=28h：无冻结 remain7 通过，有冻结 remain3 拒绝
        assertTrue(AttendanceRules.deductBalance(balance(10, 3, 0), 28).ok());
        CheckResult r = AttendanceRules.deductBalance(balance(10, 3, 4), 28);
        assertFalse(r.ok(), "frozen 是审批中预留同样占额（TC-ATT-05/06）");
        assertEquals("余额不足：剩余 3 天，本次需 3.5 天", r.msg());
    }

    @Test
    void 扣减_hours非正_拒绝() {
        assertEquals("请假时长必须大于 0", AttendanceRules.deductBalance(balance(10, 0, 0), 0).msg());
        assertEquals("请假时长必须大于 0", AttendanceRules.deductBalance(balance(10, 0, 0), -8).msg());
    }

    // ===== #3 settleAnnual：含离职当日 / 0.5 步长向下 / 钳 0 不倒扣 =====

    @Test
    void 结算_年中第183天_含离职当日钉住() {
        // 2026-07-02 是 2026 年第 183 天（含当日 +1）：10×183/365=5.0136→5；
        // 若漏 +1 按 182 天算=4.986→4.5，本断言区分
        assertEquals(5.0, AttendanceRules.settleAnnual(balance(10, 0, 0), "2026-07-02"));
        assertEquals(3.0, AttendanceRules.settleAnnual(balance(10, 2, 0), "2026-07-02"));
    }

    @Test
    void 结算_年末最后一天_365天满额() {
        // 2026-12-31 第 365 天 → 10 天满额；漏 +1 会得 9.5
        assertEquals(10.0, AttendanceRules.settleAnnual(balance(10, 0, 0), "2026-12-31"));
    }

    @Test
    void 结算_年初第一天_折算不足半天归0() {
        assertEquals(0.0, AttendanceRules.settleAnnual(balance(10, 0, 0), "2026-01-01"));
    }

    @Test
    void 结算_05步长向下取整() {
        // 2026-04-10 第 100 天：10×100/365=2.7397 → floor(×2)/2=2.5（非四舍五入 3）
        assertEquals(2.5, AttendanceRules.settleAnnual(balance(10, 0, 0), "2026-04-10"));
    }

    @Test
    void 结算_已用超折算_钳0不倒扣() {
        // 折算 5.0136 已用 8 → -2.98 钳 0（《实施办法》§12 不再扣回）
        assertEquals(0.0, AttendanceRules.settleAnnual(balance(10, 8, 0), "2026-07-02"));
    }

    // ===== #4 judgePunch：宽限边界 / 弹性 max / 中点锚定 =====

    @Test
    void 打卡_宽限内不迟到_阈值边界等于不迟到() {
        assertEquals(new PunchJudge(0, 0), AttendanceRules.judgePunch(standardShift(), "09:05", "2026-11-17"));
        assertEquals(new PunchJudge(0, 0), AttendanceRules.judgePunch(standardShift(), "09:10", "2026-11-17"));
    }

    @Test
    void 打卡_超阈值_迟到分钟按上班时刻全量起算() {
        assertEquals(new PunchJudge(11, 0), AttendanceRules.judgePunch(standardShift(), "09:11", "2026-11-17"));
        assertEquals(new PunchJudge(31, 0), AttendanceRules.judgePunch(standardShift(), "09:31", "2026-11-17"));
    }

    @Test
    void 打卡_弹性班次_宽限取max弹性与阈值() {
        HrShift flex = standardShift();
        flex.setFlexMinutes(30);
        assertEquals(new PunchJudge(0, 0), AttendanceRules.judgePunch(flex, "09:30", "2026-11-17"));
        assertEquals(new PunchJudge(31, 0), AttendanceRules.judgePunch(flex, "09:31", "2026-11-17"));
    }

    @Test
    void 打卡_早退阈值边界_下班卡只产早退() {
        assertEquals(new PunchJudge(0, 0), AttendanceRules.judgePunch(standardShift(), "17:50", "2026-11-17"));
        assertEquals(new PunchJudge(0, 11), AttendanceRules.judgePunch(standardShift(), "17:49", "2026-11-17"));
    }

    @Test
    void 打卡_半天中点锚定_上班卡不误判早退() {
        // 中点 13:30：<=中点走迟到分支（09:31 上班卡不得产「早退 8 小时」）；>中点走早退分支
        assertEquals(new PunchJudge(270, 0), AttendanceRules.judgePunch(standardShift(), "13:30", "2026-11-17"));
        assertEquals(new PunchJudge(0, 269), AttendanceRules.judgePunch(standardShift(), "13:31", "2026-11-17"));
    }

    @Test
    void 打卡_完整时间串自带日期_date仅锚定缺省() {
        assertEquals(new PunchJudge(31, 0),
                AttendanceRules.judgePunch(standardShift(), "2026-11-17 09:31", "2026-11-18"));
        assertEquals(new PunchJudge(31, 0),
                AttendanceRules.judgePunch(standardShift(), "09:31:00", "2026-11-17"));
    }

    // ===== #5 leaveHours：周末/节假日剔除 / 午休扣减 / 跨天班次恒 0 =====

    @Test
    void 请假时长_整日_扣午休8小时() {
        assertEquals(8.0, AttendanceRules.leaveHours(
                "2026-11-17 09:00", "2026-11-17 18:00", standardShift(), List.of()));
    }

    @Test
    void 请假时长_跨周末_周六日整日剔除() {
        // 2026-11-20 周五 → 2026-11-23 周一：周五 8 + 周一 8 = 16
        assertEquals(16.0, AttendanceRules.leaveHours(
                "2026-11-20 09:00", "2026-11-23 18:00", standardShift(), List.of()));
    }

    @Test
    void 请假时长_节假日整日剔除() {
        assertEquals(0.0, AttendanceRules.leaveHours(
                "2026-11-17 09:00", "2026-11-17 18:00", standardShift(), List.of("2026-11-17")));
    }

    @Test
    void 请假时长_午休重叠扣减() {
        // 11:00-14:00 共 3h，午休 12:00-13:00 重叠 1h → 2h
        assertEquals(2.0, AttendanceRules.leaveHours(
                "2026-11-17 11:00", "2026-11-17 14:00", standardShift(), List.of()));
    }

    @Test
    void 请假时长_午休列为空_视为无午休() {
        HrShift noBreak = standardShift();
        noBreak.setBreakStart(null);
        noBreak.setBreakEnd(null);
        assertEquals(4.0, AttendanceRules.leaveHours(
                "2026-11-17 09:00", "2026-11-17 13:00", noBreak, List.of()));
    }

    @Test
    void 请假时长_跨天班次_恒0冻结口径() {
        HrShift night = standardShift();
        night.setWorkStart("22:00");
        night.setWorkEnd("06:00");
        assertEquals(0.0, AttendanceRules.leaveHours(
                "2026-11-17 22:00", "2026-11-18 06:00", night, List.of()));
    }

    @Test
    void 请假时长_end不晚于start_恒0() {
        assertEquals(0.0, AttendanceRules.leaveHours(
                "2026-11-17 18:00", "2026-11-17 09:00", standardShift(), List.of()));
        assertEquals(0.0, AttendanceRules.leaveHours(
                "2026-11-17 09:00", "2026-11-17 09:00", standardShift(), List.of()));
    }

    @Test
    void 请假时长_round2两位小数() {
        // 7 分钟 = 0.11666… → 0.12
        assertEquals(0.12, AttendanceRules.leaveHours(
                "2026-11-17 09:00", "2026-11-17 09:07", standardShift(), List.of()));
    }

    // ===== #6 overtimeConvert：倍率 / §44 禁转调休钉住 =====

    @Test
    void 加班折算_工作日15_休息日2_法定假3() {
        assertEquals(new OvertimeSplit(3.0, 0), AttendanceRules.overtimeConvert(2, "workday", false));
        assertEquals(new OvertimeSplit(4.0, 0), AttendanceRules.overtimeConvert(2, "restday", false));
        assertEquals(new OvertimeSplit(6.0, 0), AttendanceRules.overtimeConvert(2, "holiday", false));
    }

    @Test
    void 加班折算_休息日转调休_1比1入账零计薪() {
        assertEquals(new OvertimeSplit(0, 2.0), AttendanceRules.overtimeConvert(2, "restday", true));
    }

    @Test
    void 加班折算_法定假与工作日_toComp忽略_劳动法44条钉住() {
        // 法定假 3 倍工资不得以调休替代；工作日加班 likewise 禁转调休（防单据层开关误配漏薪）
        assertEquals(new OvertimeSplit(6.0, 0), AttendanceRules.overtimeConvert(2, "holiday", true));
        assertEquals(new OvertimeSplit(3.0, 0), AttendanceRules.overtimeConvert(2, "workday", true));
    }

    @Test
    void 加班折算_负时长钳0_非法dayKind快速失败() {
        assertEquals(new OvertimeSplit(0, 0), AttendanceRules.overtimeConvert(-2, "workday", false));
        assertThrows(IllegalArgumentException.class, () -> AttendanceRules.overtimeConvert(2, "sunday", false));
        assertThrows(IllegalArgumentException.class, () -> AttendanceRules.overtimeRateOf("sunday"));
    }

    // ===== #7 aggregateDaily：rest 剔除 / 工时折天 / missing 与 absent 分开 =====

    @Test
    void 月聚合_应出勤剔rest_实出勤工时除8_半天假05天() {
        MonthlyAggregate agg = AttendanceRules.aggregateDaily(List.of(
                daily("normal", 8), daily("leave", 4), daily("rest", 0),
                daily("late", 8), daily("early", 8), daily("absent", 0), daily("missing", 0)));
        assertEquals(6, agg.shouldDays(), "rest 日不计应出勤");
        assertEquals(3.5, agg.actualDays(), "(8+4+8+8+0+0)/8=3.5，半天假 4h→0.5 天");
        assertEquals(4.0, agg.leaveHours(), "请假日时长=8−当日工时");
        assertEquals(0.0, agg.overtimeHours(), "overtimeHours 恒 0——由单据聚合回填不臆造");
    }

    @Test
    void 月聚合_late与early独立计数_missing不计旷工() {
        MonthlyAggregate agg = AttendanceRules.aggregateDaily(List.of(
                daily("late", 8), daily("early", 8), daily("absent", 0), daily("missing", 0)));
        assertEquals(1, agg.lateCount());
        assertEquals(1, agg.earlyCount());
        assertEquals(1, agg.absentCount(), "missing（缺卡）不计旷工——补卡后可消除（TC-ATT-08）");
    }

    @Test
    void 月聚合_空列表与null_全0不抛错() {
        MonthlyAggregate empty = AttendanceRules.aggregateDaily(List.of());
        assertEquals(0, empty.shouldDays());
        assertEquals(0.0, empty.actualDays());
        MonthlyAggregate nullRows = AttendanceRules.aggregateDaily(null);
        assertEquals(0, nullRows.shouldDays());
    }

    // ===== #8 requestHours / requestModelError：取整 / 校验序与文案对拍前端 =====

    private RequestDoc doc(String kind, String start, String end, String reason, boolean hasAttachments) {
        return new RequestDoc(kind, start, end, reason, hasAttachments);
    }

    @Test
    void 时长_补卡恒0() {
        assertEquals(0.0, AttendanceRules.requestHours(
                doc("punchFix", "2026-11-17 09:00", null, "忘打卡", false), standardShift(), null, List.of()));
    }

    @Test
    void 时长_起止格式非法_恒0() {
        assertEquals(0.0, AttendanceRules.requestHours(
                doc("leave", "2026-02-30 09:00", "2026-11-17 18:00", "x", false),
                standardShift(), leaveType("hour"), List.of()));
    }

    @Test
    void 时长_加班按原始时长_不扣午休() {
        // 11:00-14:00 加班 3h（若误扣午休会得 2h）
        assertEquals(3.0, AttendanceRules.requestHours(
                doc("overtime", "2026-11-17 11:00", "2026-11-17 14:00", "赶工", false), null, null, List.of()));
        assertEquals(0.0, AttendanceRules.requestHours(
                doc("overtime", "2026-11-17 14:00", "2026-11-17 11:00", "赶工", false), null, null, List.of()));
    }

    @Test
    void 时长_请假半天单位_向上取整4h() {
        // 09:00-12:00 原始 3h → ceil(3/4)×4=4
        assertEquals(4.0, AttendanceRules.requestHours(
                doc("leave", "2026-11-17 09:00", "2026-11-17 12:00", "家事", false),
                standardShift(), leaveType("halfDay"), List.of()));
    }

    @Test
    void 时长_请假小时单位_向上取整1h_类型缺省单位1() {
        // 09:00-11:30 原始 2.5h → ceil→3；leaveType=null 缺省单位 1 同口径
        assertEquals(3.0, AttendanceRules.requestHours(
                doc("leave", "2026-11-17 09:00", "2026-11-17 11:30", "家事", false),
                standardShift(), leaveType("hour"), List.of()));
        assertEquals(3.0, AttendanceRules.requestHours(
                doc("leave", "2026-11-17 09:00", "2026-11-17 11:30", "家事", false),
                standardShift(), null, List.of()));
    }

    @Test
    void 时长_出差外出_原始时长不取整_无班次恒0() {
        assertEquals(2.5, AttendanceRules.requestHours(
                doc("businessTrip", "2026-11-17 09:00", "2026-11-17 11:30", "客户拜访", false),
                standardShift(), null, List.of()));
        assertEquals(0.0, AttendanceRules.requestHours(
                doc("leave", "2026-11-17 09:00", "2026-11-17 18:00", "家事", false),
                null, leaveType("hour"), List.of()));
    }

    @Test
    void 模型校验_员工不存在_最先拒绝() {
        assertEquals("员工不存在", AttendanceRules.requestModelError(
                doc("leave", "bad", "bad", "", false), false, standardShift(), leaveType("hour"), List.of()));
    }

    @Test
    void 模型校验_开始时间格式_补卡与请假文案分叉() {
        assertEquals("开始时间须为 YYYY-MM-DD HH:mm 格式", AttendanceRules.requestModelError(
                doc("leave", "2026-11-17", "2026-11-17 18:00", "x", false),
                true, standardShift(), leaveType("hour"), List.of()));
        assertEquals("补卡时间须为 YYYY-MM-DD HH:mm 格式", AttendanceRules.requestModelError(
                doc("punchFix", "2026-02-30 09:00", null, "", false), true, null, null, List.of()));
    }

    @Test
    void 模型校验_补卡只校开始时间_其余免校() {
        assertEquals("", AttendanceRules.requestModelError(
                doc("punchFix", "2026-11-17 09:00", null, "", false), true, null, null, List.of()));
    }

    @Test
    void 模型校验_结束时间格式与先后序() {
        assertEquals("结束时间须为 YYYY-MM-DD HH:mm 格式", AttendanceRules.requestModelError(
                doc("leave", "2026-11-17 09:00", "bad", "x", false),
                true, standardShift(), leaveType("hour"), List.of()));
        assertEquals("结束时间须晚于开始时间", AttendanceRules.requestModelError(
                doc("leave", "2026-11-17 18:00", "2026-11-17 09:00", "x", false),
                true, standardShift(), leaveType("hour"), List.of()));
    }

    @Test
    void 模型校验_加班时长非正_拒绝() {
        assertEquals("加班时长须大于 0", AttendanceRules.requestModelError(
                doc("overtime", "2026-11-17 18:00", "2026-11-17 18:00", "", false), true, null, null, List.of()));
    }

    @Test
    void 模型校验_事由必填_先于类型校验() {
        assertEquals("事由必填", AttendanceRules.requestModelError(
                doc("leave", "2026-11-17 09:00", "2026-11-17 18:00", "  ", false),
                true, standardShift(), null, List.of()));
    }

    @Test
    void 模型校验_假期类型不存在与证明材料() {
        assertEquals("假期类型不存在", AttendanceRules.requestModelError(
                doc("leave", "2026-11-17 09:00", "2026-11-17 18:00", "病假", false),
                true, standardShift(), null, List.of()));
        HrLeaveType needAttach = leaveType("hour");
        needAttach.setNeedAttachment(true);
        assertEquals("该假期类型须上传证明材料", AttendanceRules.requestModelError(
                doc("leave", "2026-11-17 09:00", "2026-11-17 18:00", "病假", false),
                true, standardShift(), needAttach, List.of()));
        assertEquals("", AttendanceRules.requestModelError(
                doc("leave", "2026-11-17 09:00", "2026-11-17 18:00", "病假", true),
                true, standardShift(), needAttach, List.of()));
    }

    @Test
    void 模型校验_请假全落周末_时长非正拒绝() {
        assertEquals("请假时长须大于 0（周末/节假日/休息时段不计入）", AttendanceRules.requestModelError(
                doc("leave", "2026-11-21 09:00", "2026-11-21 18:00", "家事", false),
                true, standardShift(), leaveType("hour"), List.of()));
    }

    @Test
    void 模型校验_leave分支恒空节假日_R1冻结裁决对拍前端() {
        // 前端 effects L125 requestHours(doc) 缺省 holidays=[]：即使外部传入节假日表，
        // leave 时长门仍按 [] 判（时长落库由 requestHours 入参决定）——两断言区分口径
        RequestDoc onHoliday = doc("leave", "2026-11-17 09:00", "2026-11-17 18:00", "家事", false);
        assertEquals("", AttendanceRules.requestModelError(
                onHoliday, true, standardShift(), leaveType("hour"), List.of("2026-11-17")));
        assertEquals(0.0, AttendanceRules.requestHours(
                onHoliday, standardShift(), leaveType("hour"), List.of("2026-11-17")));
    }

    @Test
    void 模型校验_合法请假_通过() {
        assertEquals("", AttendanceRules.requestModelError(
                doc("leave", "2026-11-17 09:00", "2026-11-17 18:00", "家事", false),
                true, standardShift(), leaveType("hour"), List.of()));
    }

    // ===== 前置依赖：normalizeDatetime / dayKindOf（attendance-effects.ts L53/L74） =====

    @Test
    void 归一化_秒可选补00_历法非法拦截() {
        assertEquals("2026-11-17 09:00:00", AttendanceRules.normalizeDatetime("2026-11-17 09:00"));
        assertEquals("2026-11-17 09:00:30", AttendanceRules.normalizeDatetime("2026-11-17 09:00:30"));
        assertEquals("", AttendanceRules.normalizeDatetime("2026-02-30 09:00"));
        assertEquals("", AttendanceRules.normalizeDatetime(null));
        assertEquals("", AttendanceRules.normalizeDatetime("2026-11-17 24:00"));
    }

    @Test
    void 日类别_周末休息_节假日优先_非法格式归工作日() {
        assertEquals(AttendanceRules.RESTDAY, AttendanceRules.dayKindOf("2026-11-21", List.of()));
        assertEquals(AttendanceRules.RESTDAY, AttendanceRules.dayKindOf("2026-11-22", List.of()));
        assertEquals(AttendanceRules.WORKDAY, AttendanceRules.dayKindOf("2026-11-17", List.of()));
        assertEquals(AttendanceRules.HOLIDAY, AttendanceRules.dayKindOf("2026-11-17", List.of("2026-11-17")));
        assertEquals(AttendanceRules.WORKDAY, AttendanceRules.dayKindOf("2026-02-30", List.of()));
        assertEquals(AttendanceRules.WORKDAY, AttendanceRules.dayKindOf("bad", List.of()));
        assertEquals(AttendanceRules.WORKDAY, AttendanceRules.dayKindOf(null, List.of()));
    }
}