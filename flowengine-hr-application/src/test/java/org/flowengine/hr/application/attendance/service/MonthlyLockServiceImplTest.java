package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.service.impl.MonthlyLockServiceImpl;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B1-T6 月报锁定单测（覆盖清单 #14 lockMonthly/unlockMonthly）。
 * 对拍真源 attendance-effects.ts lockMonthly L593/unlockMonthly L624。钉住：locked/lockedBy/lockedTime
 * 三列写入（lockedBy=登录账号而非前端演示 'HR'）、解锁清空、幂等短路零写、无登录态兜底 system、
 * 乐观锁冲突文案。锁定后 effect/recalc/refresh 三门禁分别在 AttRequestEffectServiceImplTest
 * （生效_锁定月门禁）与 AttendanceAggregateServiceImplTest（重算_锁定月/刷新_锁定跳过）钉住。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class MonthlyLockServiceImplTest {

    private static final Long ROW = 92L;
    private static final String OPERATOR = "9001";

    @Mock
    private HrAttendanceMonthlyRepository monthlyRepository;

    @InjectMocks
    private MonthlyLockServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        login.when(LoginHelper::getUsername).thenReturn("hr01");
        return login;
    }

    private HrAttendanceMonthly row(boolean locked) {
        HrAttendanceMonthly row = new HrAttendanceMonthly();
        row.setId(ROW);
        row.setUserId(777L);
        row.setMonth("2026-11");
        row.setLocked(locked);
        row.setLockedBy(locked ? "hr01" : "");
        row.setRevision(0);
        return row;
    }

    @Test
    void 锁定_三列写入_lockedBy取登录账号() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttendanceMonthly row = row(false);
            when(monthlyRepository.selectById(ROW)).thenReturn(row);
            when(monthlyRepository.updateById(row)).thenReturn(1);

            service.lock(ROW);

            assertTrue(row.getLocked());
            assertEquals("hr01", row.getLockedBy(), "lockedBy=登录账号（实体列注释口径，非前端演示 'HR'）");
            assertNotNull(row.getLockedTime());
            assertEquals(OPERATOR, row.getUpdateBy());
            verify(monthlyRepository).updateById(row);
        }
    }

    @Test
    void 锁定_已锁定_幂等短路零写() {
        HrAttendanceMonthly row = row(true);
        when(monthlyRepository.selectById(ROW)).thenReturn(row);

        service.lock(ROW);

        verify(monthlyRepository, never()).updateById(any());
    }

    @Test
    void 解锁_清空lockedBy与lockedTime() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttendanceMonthly row = row(true);
            when(monthlyRepository.selectById(ROW)).thenReturn(row);
            when(monthlyRepository.updateById(row)).thenReturn(1);

            service.unlock(ROW);

            assertFalse(row.getLocked());
            assertEquals("", row.getLockedBy(), "前端置 '' 同口径");
            assertNull(row.getLockedTime(), "timestamp 落 null");
            verify(monthlyRepository).updateById(row);
        }
    }

    @Test
    void 解锁_未锁定_幂等短路零写() {
        HrAttendanceMonthly row = row(false);
        when(monthlyRepository.selectById(ROW)).thenReturn(row);

        service.unlock(ROW);

        verify(monthlyRepository, never()).updateById(any());
    }

    @Test
    void 锁定_月报不存在或id空_中文拒绝() {
        when(monthlyRepository.selectById(ROW)).thenReturn(null);
        assertEquals("月报不存在",
                assertThrows(ServiceException.class, () -> service.lock(ROW)).getMessage());
        assertEquals("月报 id 不能为空",
                assertThrows(ServiceException.class, () -> service.unlock(null)).getMessage());
        verify(monthlyRepository, never()).updateById(any());
    }

    @Test
    void 锁定_乐观锁冲突0行_中文拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttendanceMonthly row = row(false);
            when(monthlyRepository.selectById(ROW)).thenReturn(row);
            when(monthlyRepository.updateById(row)).thenReturn(0);
            assertEquals("数据已被其他会话修改，请刷新后重试",
                    assertThrows(ServiceException.class, () -> service.lock(ROW)).getMessage());
        }
    }

    @Test
    void 锁定_无登录态_lockedBy兜底system() {
        // 不开 LoginHelper 静态替身：无登录上下文抛错被捕获 → system（HrAudit 同口径）
        HrAttendanceMonthly row = row(false);
        when(monthlyRepository.selectById(ROW)).thenReturn(row);
        when(monthlyRepository.updateById(row)).thenReturn(1);

        service.lock(ROW);

        assertEquals("system", row.getLockedBy());
        assertEquals("system", row.getUpdateBy());
    }
}