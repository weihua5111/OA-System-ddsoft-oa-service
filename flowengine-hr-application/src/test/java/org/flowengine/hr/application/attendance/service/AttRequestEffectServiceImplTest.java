package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.service.impl.AttRequestEffectServiceImpl;
import org.flowengine.hr.application.attendance.support.AttendanceShiftResolver;
import org.flowengine.hr.application.core.support.HrJsonTestSupport;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.entity.HrPunchRecord;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrAttRequestRepository;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceLogRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.flowengine.hr.domain.attendance.repository.HrPunchRecordRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.junit.jupiter.api.BeforeAll;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B1-T6 假勤单据联动单测（覆盖清单 #9 freezeLeave / #10 effectAttRequest /
 * #11 unfreeze + resubmit 端点服务段）。对拍真源 attendance-effects.ts freezeLeave L157/
 * unfreezeLeave L195/effectLeave L229/effectOvertime L264/effectPunchFix L309/effectAttRequest L327。
 * 钉住：冻结不足零写入、freeze/unfreeze/deduct/grant 流水逐参数（amount/kind/sourceDoc/balanceId）、
 * 净额幂等（重复 submit/unfreeze 不叠加）、跨账本解冻按当前 doc 解析（I1）、effected 短路零写、
 * 锁定门禁先于一切写入、§44 工作日/法定假 compensatory 强制 false、resubmit 仅 rejected→draft 零余额联动。
 * 替身值可辨识：USER=777、DOC=8801、余额 id=51、类型 id=21、班次 id=41、操作人 9001。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class AttRequestEffectServiceImplTest {

    private static final Long DOC = 8801L;
    private static final Long USER = 777L;
    private static final Long TYPE = 21L;
    private static final Long BALANCE = 51L;
    private static final String OPERATOR = "9001";
    /** 2026-11-17 周二（工作日）；2026-11-21 周六（休息日） */
    private static final LocalDate WORKDAY = LocalDate.of(2026, 11, 17);
    private static final LocalDate RESTDAY = LocalDate.of(2026, 11, 21);

    @Mock
    private HrAttRequestRepository attRequestRepository;
    @Mock
    private HrLeaveTypeRepository leaveTypeRepository;
    @Mock
    private HrLeaveBalanceRepository leaveBalanceRepository;
    @Mock
    private HrLeaveBalanceLogRepository leaveBalanceLogRepository;
    @Mock
    private HrPunchRecordRepository punchRecordRepository;
    @Mock
    private HrAttendanceMonthlyRepository monthlyRepository;
    @Mock
    private HrEmployeeProjectionRepository employeeProjectionRepository;
    @Mock
    private AttendanceShiftResolver shiftResolver;
    @Mock
    private AttendanceAggregateService aggregateService;

    @InjectMocks
    private AttRequestEffectServiceImpl service;

    @BeforeAll
    static void bootstrapJson() {
        HrJsonTestSupport.ensureInitialized();
    }

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        login.when(LoginHelper::getNickName).thenReturn("HR操作员");
        return login;
    }

    // ===== 替身构造 =====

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

    private HrLeaveType annualType() {
        HrLeaveType type = new HrLeaveType();
        type.setId(TYPE);
        type.setName("年假");
        type.setMinUnit("hour");
        type.setNeedAttachment(false);
        type.setAnnualQuota(true);
        return type;
    }

    private HrAttRequest leaveDoc(String status) {
        HrAttRequest doc = new HrAttRequest();
        doc.setId(DOC);
        doc.setUserId(USER);
        doc.setKind("leave");
        doc.setLeaveTypeId(TYPE);
        doc.setStartTime(WORKDAY.atTime(9, 0));
        doc.setEndTime(WORKDAY.atTime(18, 0));
        doc.setReason("家事");
        doc.setApprovalStatus(status);
        doc.setRevision(1);
        return doc;
    }

    private HrLeaveBalance balance(double quota, double used, double frozen) {
        HrLeaveBalance b = new HrLeaveBalance();
        b.setId(BALANCE);
        b.setUserId(USER);
        b.setLeaveTypeId(TYPE);
        b.setYear(2026);
        b.setQuota(BigDecimal.valueOf(quota));
        b.setUsed(BigDecimal.valueOf(used));
        b.setFrozen(BigDecimal.valueOf(frozen));
        b.setRevision(0);
        return b;
    }

    private HrLeaveBalanceLog log(String kind, double amount, Long balanceId) {
        HrLeaveBalanceLog log = new HrLeaveBalanceLog();
        log.setBalanceId(balanceId);
        log.setKind(kind);
        log.setAmount(BigDecimal.valueOf(amount));
        log.setSourceDoc(String.valueOf(DOC));
        return log;
    }

    /** freezeNet 消费的流水页（selectPage(1,500,condition.sourceDoc=DOC)） */
    private void stubLogs(HrLeaveBalanceLog... logs) {
        lenient().when(leaveBalanceLogRepository.selectPage(eq(1), eq(500), any(HrLeaveBalanceLog.class)))
                .thenReturn(PageResult.of(List.of(logs), logs.length, 1, 500));
    }

    private void stubSubmitContext(HrAttRequest doc) {
        lenient().when(attRequestRepository.selectById(DOC)).thenReturn(doc);
        lenient().when(leaveTypeRepository.selectById(TYPE)).thenReturn(annualType());
        lenient().when(shiftResolver.resolveShift(USER, WORKDAY.toString())).thenReturn(standardShift());
        lenient().when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
        lenient().when(attRequestRepository.updateById(doc)).thenReturn(1);
    }

    private void stubBalance(HrLeaveBalance balance) {
        lenient().when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(balance);
        lenient().when(leaveBalanceRepository.updateById(any(HrLeaveBalance.class))).thenReturn(1);
    }

    // ===== #9 freezeLeave（submit）=====

    @Test
    void 提交_余额不足_拒绝且frozen不动零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("draft");
            stubSubmitContext(doc);
            stubLogs();
            // quota10 used3 frozen6.5 → remain0.5，请 1 天=8h 不足
            HrLeaveBalance b = balance(10, 3, 6.5);
            stubBalance(b);

            assertEquals("余额不足：剩余 0.5 天，本次需 1 天",
                    assertThrows(ServiceException.class, () -> service.submit(DOC)).getMessage());

            assertEquals(6.5, b.getFrozen().doubleValue(), "拒绝路径 frozen 不得变动");
            verify(leaveBalanceRepository, never()).updateById(any());
            verify(leaveBalanceLogRepository, never()).append(any());
            verify(attRequestRepository, never()).updateById(any());
            assertEquals("draft", doc.getApprovalStatus());
        }
    }

    @Test
    void 提交_足额_frozen加8分之1天_freeze流水逐参数钉住() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("draft");
            stubSubmitContext(doc);
            stubLogs();
            HrLeaveBalance b = balance(10, 0, 0);
            stubBalance(b);

            service.submit(DOC);

            // frozen += hours/8 = 1 天（8h 整日假）
            ArgumentCaptor<HrLeaveBalance> bc = ArgumentCaptor.forClass(HrLeaveBalance.class);
            verify(leaveBalanceRepository).updateById(bc.capture());
            assertEquals(1.0, bc.getValue().getFrozen().doubleValue());
            assertEquals(0.0, bc.getValue().getUsed().doubleValue(), "submit 只冻结不扣 used");
            assertEquals(OPERATOR, bc.getValue().getUpdateBy());

            ArgumentCaptor<HrLeaveBalanceLog> lc = ArgumentCaptor.forClass(HrLeaveBalanceLog.class);
            verify(leaveBalanceLogRepository).append(lc.capture());
            assertEquals("freeze", lc.getValue().getKind());
            assertEquals(1.0, lc.getValue().getAmount().doubleValue());
            assertEquals(BALANCE, lc.getValue().getBalanceId());
            assertEquals(String.valueOf(DOC), lc.getValue().getSourceDoc());

            assertEquals("pending", doc.getApprovalStatus());
            verify(attRequestRepository).updateById(doc);
        }
    }

    @Test
    void 提交_本单已持有冻结_净额幂等短路不叠加() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            // 前端 I2：freeze−unfreeze 净额>0 短路（重试/状态回退场景防二次冻结）
            HrAttRequest doc = leaveDoc("draft");
            stubSubmitContext(doc);
            stubLogs(log("freeze", 1.0, BALANCE));

            service.submit(DOC);

            verify(leaveBalanceRepository, never()).updateById(any());
            verify(leaveBalanceLogRepository, never()).append(any());
            assertEquals("pending", doc.getApprovalStatus(), "幂等短路仅跳过冻结，状态照常流转");
        }
    }

    @Test
    void 提交_年假无账本拒绝_非账本类型放行不冻结() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("draft");
            stubSubmitContext(doc);
            stubLogs();
            stubBalance(null);
            assertEquals("该年度无假期余额，请先发放",
                    assertThrows(ServiceException.class, () -> service.submit(DOC)).getMessage());
            verify(attRequestRepository, never()).updateById(any());
        }
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("draft");
            stubSubmitContext(doc);
            stubLogs();
            stubBalance(null);
            HrLeaveType personal = annualType();
            personal.setAnnualQuota(false);
            when(leaveTypeRepository.selectById(TYPE)).thenReturn(personal);

            service.submit(DOC);

            assertEquals("pending", doc.getApprovalStatus(), "事假类无余额行不占额度放行");
            verify(leaveBalanceRepository, never()).updateById(any());
            verify(leaveBalanceLogRepository, never()).append(any());
        }
    }

    @Test
    void 提交_非草稿_状态门先于联动拒绝() {
        HrAttRequest doc = leaveDoc("pending");
        when(attRequestRepository.selectById(DOC)).thenReturn(doc);
        assertEquals("仅草稿可提交送审",
                assertThrows(ServiceException.class, () -> service.submit(DOC)).getMessage());
        verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository);
    }

    @Test
    void 提交_模型重校员工缺失_先于冻结拒绝() {
        HrAttRequest doc = leaveDoc("draft");
        when(attRequestRepository.selectById(DOC)).thenReturn(doc);
        when(leaveTypeRepository.selectById(TYPE)).thenReturn(annualType());
        when(shiftResolver.resolveShift(USER, WORKDAY.toString())).thenReturn(standardShift());
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(null);

        assertEquals("员工不存在",
                assertThrows(ServiceException.class, () -> service.submit(DOC)).getMessage());
        verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository);
        verify(attRequestRepository, never()).updateById(any());
    }

    // ===== #10 effectAttRequest =====

    @Test
    void 生效_请假_frozen转used_unfreeze与deduct流水_重算调用钉住() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("approved");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(leaveTypeRepository.selectById(TYPE)).thenReturn(annualType());
            when(shiftResolver.resolveShift(USER, WORKDAY.toString())).thenReturn(standardShift());
            when(attRequestRepository.updateById(doc)).thenReturn(1);
            stubLogs(log("freeze", 1.0, BALANCE));
            stubBalance(balance(10, 0, 1));

            service.effect(DOC);

            ArgumentCaptor<HrLeaveBalance> bc = ArgumentCaptor.forClass(HrLeaveBalance.class);
            verify(leaveBalanceRepository).updateById(bc.capture());
            assertEquals(1.0, bc.getValue().getUsed().doubleValue(), "used += 1 天");
            assertEquals(0.0, bc.getValue().getFrozen().doubleValue(), "本单冻结净额释放");

            // 流水序：先 unfreeze 释放再 deduct 扣减（前端 L246-252 同序）
            ArgumentCaptor<HrLeaveBalanceLog> lc = ArgumentCaptor.forClass(HrLeaveBalanceLog.class);
            verify(leaveBalanceLogRepository, times(2)).append(lc.capture());
            assertEquals("unfreeze", lc.getAllValues().get(0).getKind());
            assertEquals(1.0, lc.getAllValues().get(0).getAmount().doubleValue());
            assertEquals("deduct", lc.getAllValues().get(1).getKind());
            assertEquals(1.0, lc.getAllValues().get(1).getAmount().doubleValue());
            for (HrLeaveBalanceLog l : lc.getAllValues()) {
                assertEquals(BALANCE, l.getBalanceId());
                assertEquals(String.valueOf(DOC), l.getSourceDoc());
            }

            assertEquals("effected", doc.getApprovalStatus());
            assertEquals(8.0, doc.getHours().doubleValue(), "生效时重算时长回填");
            verify(aggregateService).recalcDaily(USER, WORKDAY);
        }
    }

    @Test
    void 生效_请假审批期间额度收窄_不足整体拒绝零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("approved");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(leaveTypeRepository.selectById(TYPE)).thenReturn(annualType());
            when(shiftResolver.resolveShift(USER, WORKDAY.toString())).thenReturn(standardShift());
            stubLogs(log("freeze", 1.0, BALANCE));
            // quota10 used9.5 → remain0.5 < 需 1 天（审批期间被结算/调整收窄）
            stubBalance(balance(10, 9.5, 1));

            assertEquals("余额不足：剩余 0.5 天，本次需 1 天",
                    assertThrows(ServiceException.class, () -> service.effect(DOC)).getMessage());
            verify(leaveBalanceRepository, never()).updateById(any());
            verify(leaveBalanceLogRepository, never()).append(any());
            verify(attRequestRepository, never()).updateById(any());
            verifyNoInteractions(aggregateService);
            assertEquals("approved", doc.getApprovalStatus());
        }
    }

    @Test
    void 生效_休息日加班转调休_grant入账_倍率回填月报() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = new HrAttRequest();
            doc.setId(DOC);
            doc.setUserId(USER);
            doc.setKind("overtime");
            doc.setStartTime(RESTDAY.atTime(10, 0));
            doc.setEndTime(RESTDAY.atTime(12, 0));
            doc.setCompensatory(true);
            doc.setApprovalStatus("approved");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(attRequestRepository.updateById(doc)).thenReturn(1);
            HrLeaveType compType = new HrLeaveType();
            compType.setId(22L);
            compType.setName("调休");
            when(leaveTypeRepository.selectPage(eq(1), anyInt(), any())).thenReturn(
                    PageResult.of(List.of(annualType(), compType), 2, 1, 500));
            HrLeaveBalance compBalance = balance(0.5, 0, 0);
            compBalance.setId(52L);
            compBalance.setLeaveTypeId(22L);
            when(leaveBalanceRepository.selectByUserTypeYear(USER, 22L, 2026)).thenReturn(compBalance);
            when(leaveBalanceRepository.updateById(compBalance)).thenReturn(1);

            service.effect(DOC);

            // 2h 调休 1:1 → 0.25 天 grant；既有账本 quota 0.5→0.75
            assertEquals(0.75, compBalance.getQuota().doubleValue());
            ArgumentCaptor<HrLeaveBalanceLog> lc = ArgumentCaptor.forClass(HrLeaveBalanceLog.class);
            verify(leaveBalanceLogRepository).append(lc.capture());
            assertEquals("grant", lc.getValue().getKind());
            assertEquals(0.25, lc.getValue().getAmount().doubleValue());
            assertEquals(52L, lc.getValue().getBalanceId());

            assertEquals(2.0, doc.getOvertimeRate().doubleValue(), "休息日倍率 2 回填单据");
            assertTrue(doc.getCompensatory());
            assertEquals(2.0, doc.getHours().doubleValue());
            assertEquals("effected", doc.getApprovalStatus());
            // 加班不改日汇总，计薪时长由月报回填（归属起始月）
            verify(aggregateService).backfillOvertimeHours(USER, "2026-11");
            verify(aggregateService, never()).recalcDaily(any(), any());
        }
    }

    @Test
    void 生效_调休账本缺失_自动建账quota起账() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = new HrAttRequest();
            doc.setId(DOC);
            doc.setUserId(USER);
            doc.setKind("overtime");
            doc.setStartTime(RESTDAY.atTime(10, 0));
            doc.setEndTime(RESTDAY.atTime(12, 0));
            doc.setCompensatory(true);
            doc.setApprovalStatus("approved");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(attRequestRepository.updateById(doc)).thenReturn(1);
            HrLeaveType compType = new HrLeaveType();
            compType.setId(22L);
            compType.setName("调休");
            when(leaveTypeRepository.selectPage(eq(1), anyInt(), any())).thenReturn(
                    PageResult.of(List.of(compType), 1, 1, 500));
            when(leaveBalanceRepository.selectByUserTypeYear(USER, 22L, 2026)).thenReturn(null);

            service.effect(DOC);

            ArgumentCaptor<HrLeaveBalance> bc = ArgumentCaptor.forClass(HrLeaveBalance.class);
            verify(leaveBalanceRepository).insert(bc.capture());
            assertEquals(0.25, bc.getValue().getQuota().doubleValue());
            assertEquals(0.0, bc.getValue().getUsed().doubleValue());
            assertEquals(0.0, bc.getValue().getFrozen().doubleValue());
            assertEquals(22L, bc.getValue().getLeaveTypeId());
            assertEquals(2026, bc.getValue().getYear());
            verify(leaveBalanceRepository, never()).updateById(any());
        }
    }

    @Test
    void 生效_工作日加班compensatory强制false_劳动法44条钉住() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = new HrAttRequest();
            doc.setId(DOC);
            doc.setUserId(USER);
            doc.setKind("overtime");
            doc.setStartTime(WORKDAY.atTime(18, 0));
            doc.setEndTime(WORKDAY.atTime(20, 0));
            doc.setCompensatory(true);
            doc.setApprovalStatus("approved");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(attRequestRepository.updateById(doc)).thenReturn(1);

            service.effect(DOC);

            assertFalse(doc.getCompensatory(), "工作日加班禁转调休，单据字段同步纠偏防误配漏薪");
            assertEquals(1.5, doc.getOvertimeRate().doubleValue());
            verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository);
            verify(aggregateService).backfillOvertimeHours(USER, "2026-11");
        }
    }

    @Test
    void 生效_补卡_manual来源打卡落库_当日重算() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = new HrAttRequest();
            doc.setId(DOC);
            doc.setUserId(USER);
            doc.setKind("punchFix");
            doc.setStartTime(WORKDAY.atTime(9, 0));
            doc.setReason("忘打卡");
            doc.setApprovalStatus("approved");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(attRequestRepository.updateById(doc)).thenReturn(1);

            service.effect(DOC);

            ArgumentCaptor<HrPunchRecord> pc = ArgumentCaptor.forClass(HrPunchRecord.class);
            verify(punchRecordRepository).insert(pc.capture());
            assertEquals("manual", pc.getValue().getSource());
            assertEquals(USER, pc.getValue().getUserId());
            assertEquals(WORKDAY.atTime(9, 0), pc.getValue().getPunchTime());
            assertEquals("忘打卡", pc.getValue().getRemark());
            assertEquals("effected", doc.getApprovalStatus());
            verify(aggregateService).recalcDaily(USER, WORKDAY);
            verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository);
        }
    }

    @Test
    void 生效_effected幂等短路_零写入零门禁() {
        HrAttRequest doc = leaveDoc("effected");
        when(attRequestRepository.selectById(DOC)).thenReturn(doc);

        service.effect(DOC);

        verify(attRequestRepository, never()).updateById(any());
        verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository,
                monthlyRepository, aggregateService, punchRecordRepository);
    }

    @Test
    void 生效_非approved_拒绝() {
        HrAttRequest doc = leaveDoc("pending");
        when(attRequestRepository.selectById(DOC)).thenReturn(doc);
        assertEquals("仅已审批通过的假勤单据可生效",
                assertThrows(ServiceException.class, () -> service.effect(DOC)).getMessage());
        verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository, aggregateService);
    }

    @Test
    void 生效_锁定月门禁_先于一切写入整体拒绝() {
        HrAttRequest doc = leaveDoc("approved");
        when(attRequestRepository.selectById(DOC)).thenReturn(doc);
        HrAttendanceMonthly locked = new HrAttendanceMonthly();
        locked.setLocked(true);
        when(monthlyRepository.selectByUserMonth(USER, "2026-11")).thenReturn(locked);

        assertEquals("该员工 2026-11 月报已锁定，单据生效涉及该月一律拒绝",
                assertThrows(ServiceException.class, () -> service.effect(DOC)).getMessage());
        verify(attRequestRepository, never()).updateById(any());
        verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository,
                aggregateService, punchRecordRepository);
        assertEquals("approved", doc.getApprovalStatus());
    }

    // ===== #11 unfreeze（reject/cancel）=====

    @Test
    void 驳回_pending解冻_frozen减净额_unfreeze流水钉住() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("pending");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(attRequestRepository.updateById(doc)).thenReturn(1);
            stubLogs(log("freeze", 1.0, BALANCE));
            HrLeaveBalance b = balance(10, 0, 1);
            stubBalance(b);

            service.reject(DOC, "资料不全");

            assertEquals(0.0, b.getFrozen().doubleValue());
            ArgumentCaptor<HrLeaveBalanceLog> lc = ArgumentCaptor.forClass(HrLeaveBalanceLog.class);
            verify(leaveBalanceLogRepository).append(lc.capture());
            assertEquals("unfreeze", lc.getValue().getKind());
            assertEquals(1.0, lc.getValue().getAmount().doubleValue());
            assertEquals(String.valueOf(DOC), lc.getValue().getSourceDoc());
            assertEquals("rejected", doc.getApprovalStatus());
            assertEquals("HR操作员", doc.getApprovedBy(), "审批留痕服务端写防伪造");
            assertEquals("资料不全", doc.getApprovalComment());
        }
    }

    @Test
    void 驳回_非pending_预检先于解冻_不白白释放冻结() {
        HrAttRequest doc = leaveDoc("approved");
        when(attRequestRepository.selectById(DOC)).thenReturn(doc);
        assertEquals("单据状态 approved 不允许操作 reject",
                assertThrows(ServiceException.class, () -> service.reject(DOC, "x")).getMessage());
        verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository);
        verify(attRequestRepository, never()).updateById(any());
    }

    @Test
    void 撤销_approved释放冻结() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("approved");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(attRequestRepository.updateById(doc)).thenReturn(1);
            stubLogs(log("freeze", 1.0, BALANCE));
            HrLeaveBalance b = balance(10, 0, 1);
            stubBalance(b);

            service.cancel(DOC);

            assertEquals(0.0, b.getFrozen().doubleValue());
            assertEquals("cancelled", doc.getApprovalStatus());
        }
    }

    @Test
    void 撤销_draft净额0短路_零余额写() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("draft");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(attRequestRepository.updateById(doc)).thenReturn(1);
            stubLogs();

            service.cancel(DOC);

            assertEquals("cancelled", doc.getApprovalStatus());
            verify(leaveBalanceRepository, never()).updateById(any());
            verify(leaveBalanceLogRepository, never()).append(any());
        }
    }

    @Test
    void 解冻_跨账本_按当前doc解析不落回旧账本() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            // 前端 I1：驳回→重提改类型后，freeze 流水 balanceId=51 是旧账本；
            // 解冻必须落当前 doc 解析的新账本 52，否则新账本 frozen 永久泄漏
            HrAttRequest doc = leaveDoc("pending");
            doc.setLeaveTypeId(22L);
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(attRequestRepository.updateById(doc)).thenReturn(1);
            stubLogs(log("freeze", 1.0, BALANCE));
            HrLeaveBalance newLedger = balance(5, 0, 1);
            newLedger.setId(52L);
            newLedger.setLeaveTypeId(22L);
            when(leaveBalanceRepository.selectByUserTypeYear(USER, 22L, 2026)).thenReturn(newLedger);
            when(leaveBalanceRepository.updateById(newLedger)).thenReturn(1);

            service.reject(DOC, "改类型重提");

            verify(leaveBalanceRepository).selectByUserTypeYear(USER, 22L, 2026);
            assertEquals(0.0, newLedger.getFrozen().doubleValue());
            ArgumentCaptor<HrLeaveBalanceLog> lc = ArgumentCaptor.forClass(HrLeaveBalanceLog.class);
            verify(leaveBalanceLogRepository).append(lc.capture());
            assertEquals(52L, lc.getValue().getBalanceId(), "unfreeze 流水落新账本而非首条 freeze 的旧账本");
        }
    }

    @Test
    void 解冻_净额0幂等_重复调用不叠加() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("pending");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(attRequestRepository.updateById(doc)).thenReturn(1);
            stubLogs(log("freeze", 1.0, BALANCE), log("unfreeze", 1.0, BALANCE));

            service.reject(DOC, "重复回调");

            verify(leaveBalanceRepository, never()).updateById(any());
            verify(leaveBalanceLogRepository, never()).append(any());
            assertEquals("rejected", doc.getApprovalStatus());
        }
    }

    @Test
    void 撤销_effected无cancel迁移_拒绝() {
        HrAttRequest doc = leaveDoc("effected");
        when(attRequestRepository.selectById(DOC)).thenReturn(doc);
        assertEquals("单据状态 effected 不允许操作 cancel",
                assertThrows(ServiceException.class, () -> service.cancel(DOC)).getMessage());
        verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository);
    }

    // ===== resubmit（B1-T6 端点服务段：前端 hr-doc-drawer rejected 态消费）=====

    @Test
    void 重提_rejected退草稿_零余额联动() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttRequest doc = leaveDoc("rejected");
            when(attRequestRepository.selectById(DOC)).thenReturn(doc);
            when(attRequestRepository.updateById(doc)).thenReturn(1);

            service.resubmit(DOC);

            assertEquals("draft", doc.getApprovalStatus());
            assertEquals(OPERATOR, doc.getUpdateBy());
            verify(attRequestRepository).updateById(doc);
            // rejected 在 reject 事务内已解冻，resubmit 零余额写；再冻结由 submit 承载
            verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository, aggregateService);
        }
    }

    @Test
    void 重提_非rejected_拒绝() {
        HrAttRequest doc = leaveDoc("pending");
        when(attRequestRepository.selectById(DOC)).thenReturn(doc);
        assertEquals("单据状态 pending 不允许操作 resubmit",
                assertThrows(ServiceException.class, () -> service.resubmit(DOC)).getMessage());
        verify(attRequestRepository, never()).updateById(any());
    }
}