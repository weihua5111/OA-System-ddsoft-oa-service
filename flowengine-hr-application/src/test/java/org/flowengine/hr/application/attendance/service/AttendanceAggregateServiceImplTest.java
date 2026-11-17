package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.service.impl.AttendanceAggregateServiceImpl;
import org.flowengine.hr.application.attendance.support.AttendanceShiftResolver;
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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B1-T6 考勤聚合单测（覆盖清单 #12 recalcDaily / #13 refreshMonthly +
 * 加班计薪回填 backfillOvertimeHours）。对拍真源 attendance-effects.ts recalcDaily L368/
 * refreshMonthly L524/overtimePayHoursOf L530。钉住：upsert 存在 update 保留行 id/不存在 insert、
 * 锁定月拒重算（TC-ATT-09）、周末 rest、请假覆盖工时=窗口−覆盖、缺卡 missing 不计旷工、
 * 月报锁定跳过计数、离职不产生月报义务、无日汇总不臆造零行、加班 payHours 倍率聚合归属起始月、
 * 同 workDate 孤行月报只计最新行不翻倍（B1-T5 修复轮 R1 Important-1）。
 * 替身值可辨识：USER=777、日汇总行 id=91、月报行 id=92、班次 id=41、操作人 9001。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class AttendanceAggregateServiceImplTest {

    private static final Long USER = 777L;
    private static final String OPERATOR = "9001";
    private static final LocalDate WORKDAY = LocalDate.of(2026, 11, 17);
    private static final LocalDate RESTDAY = LocalDate.of(2026, 11, 21);
    private static final String MONTH = "2026-11";

    @Mock
    private HrAttendanceDailyRepository dailyRepository;
    @Mock
    private HrAttendanceMonthlyRepository monthlyRepository;
    @Mock
    private HrPunchRecordRepository punchRecordRepository;
    @Mock
    private HrAttRequestRepository attRequestRepository;
    @Mock
    private HrEmployeeProjectionRepository employeeProjectionRepository;
    @Mock
    private AttendanceShiftResolver shiftResolver;

    @InjectMocks
    private AttendanceAggregateServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrShift standardShift() {
        HrShift shift = new HrShift();
        shift.setId(41L);
        shift.setWorkStart("09:00");
        shift.setWorkEnd("18:00");
        shift.setBreakStart("12:00");
        shift.setBreakEnd("13:00");
        shift.setFlexMinutes(0);
        shift.setLateThreshold(10);
        shift.setEarlyThreshold(10);
        return shift;
    }

    private HrPunchRecord punch(LocalDateTime time) {
        HrPunchRecord rec = new HrPunchRecord();
        rec.setUserId(USER);
        rec.setPunchTime(time);
        return rec;
    }

    private HrAttendanceDaily daily(Long id, LocalDate workDate, String status, double workHours) {
        HrAttendanceDaily row = new HrAttendanceDaily();
        row.setId(id);
        row.setUserId(USER);
        row.setWorkDate(workDate);
        row.setStatus(status);
        row.setWorkHours(BigDecimal.valueOf(workHours));
        return row;
    }

    private HrEmployeeView emp(Long userId, String empStatus) {
        HrEmployeeView emp = new HrEmployeeView();
        emp.setUserId(userId);
        emp.setEmpStatus(empStatus);
        emp.setStatus("0");
        return emp;
    }

    private HrAttRequest overtimeDoc(LocalDate date, int fromHour, int toHour, boolean compensatory) {
        HrAttRequest doc = new HrAttRequest();
        doc.setUserId(USER);
        doc.setKind("overtime");
        doc.setStartTime(date.atTime(fromHour, 0));
        doc.setEndTime(date.atTime(toHour, 0));
        doc.setCompensatory(compensatory);
        doc.setApprovalStatus("effected");
        return doc;
    }

    /** recalc 公共上下文：员工存在 + 月报未锁定（null）+ 标准班 + 无覆盖单据 */
    private void stubRecalcContext(LocalDate date) {
        lenient().when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp(USER, "regular"));
        lenient().when(monthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(null);
        lenient().when(shiftResolver.resolveShift(USER, date.toString())).thenReturn(standardShift());
        lenient().when(attRequestRepository.selectByUserKindStatus(USER, null, "effected")).thenReturn(List.of());
    }

    private void stubPunches(LocalDate date, HrPunchRecord... records) {
        lenient().when(punchRecordRepository.selectByUserDateRange(
                USER, date.atStartOfDay(), date.atTime(23, 59, 59))).thenReturn(List.of(records));
    }

    // ===== #12 recalcDaily：upsert / 锁定门禁 / 日判定 =====

    @Test
    void 重算_无既有行_insert逐字段钉住() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubRecalcContext(WORKDAY);
            stubPunches(WORKDAY, punch(WORKDAY.atTime(9, 0)), punch(WORKDAY.atTime(18, 0)));
            when(dailyRepository.selectByUserDate(USER, WORKDAY)).thenReturn(null);

            service.recalcDaily(USER, WORKDAY);

            ArgumentCaptor<HrAttendanceDaily> dc = ArgumentCaptor.forClass(HrAttendanceDaily.class);
            verify(dailyRepository).insert(dc.capture());
            verify(dailyRepository, never()).updateById(any());
            HrAttendanceDaily row = dc.getValue();
            assertEquals(USER, row.getUserId());
            assertEquals(WORKDAY, row.getWorkDate());
            assertEquals(41L, row.getShiftId());
            assertEquals("normal", row.getStatus());
            assertEquals(8.0, row.getWorkHours().doubleValue(), "工时=班次窗口 8h（扣午休），迟到早退另计分钟不减工时");
            assertEquals(0, row.getLateMinutes());
            assertEquals(0, row.getEarlyMinutes());
            assertEquals("0", row.getDelFlag());
            assertEquals(0, row.getRevision());
            assertEquals(OPERATOR, row.getCreateBy());
        }
    }

    @Test
    void 重算_既有行_原位update保留行id不产生第二行() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubRecalcContext(WORKDAY);
            stubPunches(WORKDAY, punch(WORKDAY.atTime(9, 0)), punch(WORKDAY.atTime(18, 0)));
            HrAttendanceDaily existing = daily(91L, WORKDAY, "absent", 0);
            when(dailyRepository.selectByUserDate(USER, WORKDAY)).thenReturn(existing);
            when(dailyRepository.updateById(existing)).thenReturn(1);

            HrAttendanceDaily out = service.recalcDaily(USER, WORKDAY);

            assertSame(existing, out, "R39：原位替换保留行 id，下游引用不漂移");
            assertEquals(91L, out.getId());
            assertEquals("normal", out.getStatus());
            assertEquals(8.0, out.getWorkHours().doubleValue());
            verify(dailyRepository).updateById(existing);
            verify(dailyRepository, never()).insert(any());
        }
    }

    @Test
    void 重算_锁定月_显式拒绝零写入() {
        stubRecalcContext(WORKDAY);
        HrAttendanceMonthly locked = new HrAttendanceMonthly();
        locked.setLocked(true);
        when(monthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(locked);

        assertEquals("该员工当月月报已锁定，禁止重算日汇总",
                assertThrows(ServiceException.class, () -> service.recalcDaily(USER, WORKDAY)).getMessage());
        verify(dailyRepository, never()).insert(any());
        verify(dailyRepository, never()).updateById(any());
        verifyNoInteractions(punchRecordRepository);
    }

    @Test
    void 重算_员工不存在_静默跳过不阻断批量() {
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(null);
        assertNull(service.recalcDaily(USER, WORKDAY));
        verifyNoInteractions(shiftResolver, dailyRepository, punchRecordRepository);
    }

    @Test
    void 重算_周末_rest零工时不做日判定() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubRecalcContext(RESTDAY);
            when(dailyRepository.selectByUserDate(USER, RESTDAY)).thenReturn(null);

            service.recalcDaily(USER, RESTDAY);

            ArgumentCaptor<HrAttendanceDaily> dc = ArgumentCaptor.forClass(HrAttendanceDaily.class);
            verify(dailyRepository).insert(dc.capture());
            assertEquals("rest", dc.getValue().getStatus());
            assertEquals(0.0, dc.getValue().getWorkHours().doubleValue());
            verifyNoInteractions(punchRecordRepository);
        }
    }

    @Test
    void 重算_请假覆盖3小时_工时窗口减覆盖() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubRecalcContext(WORKDAY);
            stubPunches(WORKDAY, punch(WORKDAY.atTime(9, 0)), punch(WORKDAY.atTime(18, 0)));
            HrAttRequest leave = new HrAttRequest();
            leave.setKind("leave");
            leave.setStartTime(WORKDAY.atTime(9, 0));
            leave.setEndTime(WORKDAY.atTime(12, 0));
            when(attRequestRepository.selectByUserKindStatus(USER, null, "effected")).thenReturn(List.of(leave));
            when(dailyRepository.selectByUserDate(USER, WORKDAY)).thenReturn(null);

            service.recalcDaily(USER, WORKDAY);

            ArgumentCaptor<HrAttendanceDaily> dc = ArgumentCaptor.forClass(HrAttendanceDaily.class);
            verify(dailyRepository).insert(dc.capture());
            assertEquals("leave", dc.getValue().getStatus(), "覆盖优先取 leave");
            assertEquals(5.0, dc.getValue().getWorkHours().doubleValue(), "8h 窗口−3h 覆盖=5（原始交集不取整）");
        }
    }

    @Test
    void 重算_单卡missing不计旷工_无卡absent() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubRecalcContext(WORKDAY);
            stubPunches(WORKDAY, punch(WORKDAY.atTime(9, 0)));
            when(dailyRepository.selectByUserDate(USER, WORKDAY)).thenReturn(null);

            service.recalcDaily(USER, WORKDAY);

            ArgumentCaptor<HrAttendanceDaily> dc = ArgumentCaptor.forClass(HrAttendanceDaily.class);
            verify(dailyRepository).insert(dc.capture());
            assertEquals("missing", dc.getValue().getStatus(), "缺卡补卡后可消除（TC-ATT-08），不计旷工");
        }
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubRecalcContext(WORKDAY);
            stubPunches(WORKDAY);
            when(dailyRepository.selectByUserDate(USER, WORKDAY)).thenReturn(null);

            service.recalcDaily(USER, WORKDAY);

            ArgumentCaptor<HrAttendanceDaily> dc = ArgumentCaptor.forClass(HrAttendanceDaily.class);
            verify(dailyRepository, org.mockito.Mockito.times(2)).insert(dc.capture());
            assertEquals("absent", dc.getAllValues().get(1).getStatus(), "无卡且无覆盖=全旷工");
        }
    }

    @Test
    void 重算_迟到11分钟_status取late_分钟落列() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubRecalcContext(WORKDAY);
            stubPunches(WORKDAY, punch(WORKDAY.atTime(9, 11)), punch(WORKDAY.atTime(18, 0)));
            when(dailyRepository.selectByUserDate(USER, WORKDAY)).thenReturn(null);

            service.recalcDaily(USER, WORKDAY);

            ArgumentCaptor<HrAttendanceDaily> dc = ArgumentCaptor.forClass(HrAttendanceDaily.class);
            verify(dailyRepository).insert(dc.capture());
            assertEquals("late", dc.getValue().getStatus());
            assertEquals(11, dc.getValue().getLateMinutes());
            assertEquals(8.0, dc.getValue().getWorkHours().doubleValue(), "迟到不减工时");
        }
    }

    // ===== #13 refreshMonthly：aggregateDaily 消费 / locked 跳过 / upsert =====

    @Test
    void 刷新_月份格式非法_拒绝() {
        assertEquals("月份须为 YYYY-MM 格式",
                assertThrows(ServiceException.class, () -> service.refreshMonthly("2026-13")).getMessage());
        assertEquals("月份须为 YYYY-MM 格式",
                assertThrows(ServiceException.class, () -> service.refreshMonthly(null)).getMessage());
        verifyNoInteractions(employeeProjectionRepository, monthlyRepository);
    }

    @Test
    void 刷新_在职insert聚合_锁定跳过计数_离职不产生月报义务() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrEmployeeView regular = emp(USER, "regular");
            HrEmployeeView probationLocked = emp(778L, "probation");
            HrEmployeeView left = emp(779L, "left");
            when(employeeProjectionRepository.selectEmployeePage(1, 500, null, null, "0"))
                    .thenReturn(PageResult.of(List.of(regular, probationLocked, left), 3, 1, 500));
            when(monthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(null);
            HrAttendanceMonthly lockedRow = new HrAttendanceMonthly();
            lockedRow.setLocked(true);
            when(monthlyRepository.selectByUserMonth(778L, MONTH)).thenReturn(lockedRow);
            when(dailyRepository.selectByUserDateRange(USER, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                    .thenReturn(List.of(daily(null, WORKDAY, "normal", 8), daily(null, WORKDAY.plusDays(1), "leave", 4)));
            // 工作日加班 2h → payHours 3（倍率 1.5）
            when(attRequestRepository.selectByUserKindStatus(USER, "overtime", "effected"))
                    .thenReturn(List.of(overtimeDoc(WORKDAY, 18, 20, false)));

            String msg = service.refreshMonthly(MONTH);

            assertEquals("已刷新 1 人月报，跳过锁定 1 人", msg);
            ArgumentCaptor<HrAttendanceMonthly> mc = ArgumentCaptor.forClass(HrAttendanceMonthly.class);
            verify(monthlyRepository).insert(mc.capture());
            HrAttendanceMonthly row = mc.getValue();
            assertEquals(USER, row.getUserId());
            assertEquals(MONTH, row.getMonth());
            assertEquals(2.0, row.getShouldDays().doubleValue());
            assertEquals(1.5, row.getActualDays().doubleValue(), "(8+4)/8=1.5，半天假 4h→0.5 天");
            assertEquals(4.0, row.getLeaveHours().doubleValue());
            assertEquals(3.0, row.getOvertimeHours().doubleValue(), "overtimeHours 从已生效加班单 payHours 回填");
            assertFalse(row.getLocked());
            assertEquals(OPERATOR, row.getCreateBy());
            verify(dailyRepository, never()).selectByUserDateRange(eq(778L), any(), any());
            verify(monthlyRepository, never()).selectByUserMonth(779L, MONTH);
        }
    }

    @Test
    void 刷新_既有未锁定行_update保留行id() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(employeeProjectionRepository.selectEmployeePage(1, 500, null, null, "0"))
                    .thenReturn(PageResult.of(List.of(emp(USER, "regular")), 1, 1, 500));
            HrAttendanceMonthly existing = new HrAttendanceMonthly();
            existing.setId(92L);
            existing.setUserId(USER);
            existing.setMonth(MONTH);
            existing.setLocked(false);
            when(monthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(existing);
            when(monthlyRepository.updateById(existing)).thenReturn(1);
            when(dailyRepository.selectByUserDateRange(USER, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                    .thenReturn(List.of(daily(null, WORKDAY, "normal", 8)));
            when(attRequestRepository.selectByUserKindStatus(USER, "overtime", "effected")).thenReturn(List.of());

            String msg = service.refreshMonthly(MONTH);

            assertEquals("已刷新 1 人月报", msg);
            assertEquals(92L, existing.getId(), "upsert by (user,month) 保留行 id");
            assertEquals(1.0, existing.getShouldDays().doubleValue());
            assertEquals(1.0, existing.getActualDays().doubleValue());
            assertEquals(0.0, existing.getOvertimeHours().doubleValue());
            verify(monthlyRepository).updateById(existing);
            verify(monthlyRepository, never()).insert(any());
        }
    }

    @Test
    void 刷新_无日汇总且无既有月报_不臆造零行() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(employeeProjectionRepository.selectEmployeePage(1, 500, null, null, "0"))
                    .thenReturn(PageResult.of(List.of(emp(USER, "regular")), 1, 1, 500));
            when(monthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(null);
            when(dailyRepository.selectByUserDateRange(USER, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                    .thenReturn(List.of());

            assertEquals("已刷新 0 人月报", service.refreshMonthly(MONTH));
            verify(monthlyRepository, never()).insert(any());
            verify(monthlyRepository, never()).updateById(any());
        }
    }

    @Test
    void 刷新_同workDate双行孤行_月报只计最新行不翻倍() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(employeeProjectionRepository.selectEmployeePage(1, 500, null, null, "0"))
                    .thenReturn(PageResult.of(List.of(emp(USER, "regular")), 1, 1, 500));
            when(monthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(null);
            // 并发双插孤行场景（B1-T5 修复轮 R1 Important-1）：同 workDate 两行，查询按 workDate,id
            // 升序返回——旧行 id=91（leave 0h→假 8h）在前，最新行 id=92（leave 4h→假 4h）在后
            when(dailyRepository.selectByUserDateRange(USER, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                    .thenReturn(List.of(daily(91L, WORKDAY, "leave", 0), daily(92L, WORKDAY, "leave", 4)));
            when(attRequestRepository.selectByUserKindStatus(USER, "overtime", "effected")).thenReturn(List.of());

            assertEquals("已刷新 1 人月报", service.refreshMonthly(MONTH));

            ArgumentCaptor<HrAttendanceMonthly> mc = ArgumentCaptor.forClass(HrAttendanceMonthly.class);
            verify(monthlyRepository).insert(mc.capture());
            HrAttendanceMonthly row = mc.getValue();
            assertEquals(1.0, row.getShouldDays().doubleValue(), "同 workDate 去重只计 1 天，孤行不翻倍（翻倍=2）");
            assertEquals(0.5, row.getActualDays().doubleValue(), "只计最新行 4h/8=0.5（计旧行=0，双计=0.5 但 shouldDays 已钉住）");
            assertEquals(4.0, row.getLeaveHours().doubleValue(),
                    "只计最新行假 4h（计旧行=8，双计=12）——防孤行放大 P2 薪酬输入后被 lock 冻结");
        }
    }

    // ===== 加班计薪回填（#10 月报回填消费段）=====

    @Test
    void 回填_payHours倍率聚合_调休0计薪_跨月单归属起始月() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttendanceMonthly row = new HrAttendanceMonthly();
            row.setId(92L);
            row.setLocked(false);
            row.setOvertimeHours(BigDecimal.ZERO);
            when(monthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(row);
            when(monthlyRepository.updateById(row)).thenReturn(1);
            when(attRequestRepository.selectByUserKindStatus(USER, "overtime", "effected")).thenReturn(List.of(
                    overtimeDoc(WORKDAY, 18, 20, false),                 // 工作日 2h×1.5=3
                    overtimeDoc(RESTDAY, 10, 12, true),                  // 休息日转调休 payHours=0
                    overtimeDoc(RESTDAY, 14, 16, false),                 // 休息日 2h×2=4
                    overtimeDoc(LocalDate.of(2026, 10, 30), 18, 20, false))); // 归属 10 月不计

            service.backfillOvertimeHours(USER, MONTH);

            assertEquals(7.0, row.getOvertimeHours().doubleValue(), "3+0+4=7，跨月单不混入");
            assertEquals(OPERATOR, row.getUpdateBy());
            verify(monthlyRepository).updateById(row);
        }
    }

    @Test
    void 回填_锁定行或无月报行_跳过不臆造() {
        HrAttendanceMonthly locked = new HrAttendanceMonthly();
        locked.setLocked(true);
        when(monthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(locked);
        service.backfillOvertimeHours(USER, MONTH);
        verify(monthlyRepository, never()).updateById(any());

        when(monthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(null);
        service.backfillOvertimeHours(USER, MONTH);
        verify(monthlyRepository, never()).insert(any());
        verifyNoInteractions(attRequestRepository);
    }
}