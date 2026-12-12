package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.application.support.PmResourceScope;
import org.flowengine.pm.domain.model.entity.PmLeave;
import org.flowengine.pm.domain.repository.PmCalendarRepository;
import org.flowengine.pm.domain.repository.PmCapacityRepository;
import org.flowengine.pm.domain.repository.PmLeaveRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.model.entity.PmCapacity;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * 资源负载应用服务行为锁定（M4 pm P1 剥离前置）：
 * 周工时 1–80、请假 0–24、日期区间顺序、删除清单必填。
 * 剥离 MP 注解后本测试原样复跑。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmResourceApplicationServiceTest extends PmApplicationTestSupport {

    @Mock
    private PmTaskRepository taskRepository;
    @Mock
    private PmCapacityRepository capacityRepository;
    @Mock
    private PmLeaveRepository leaveRepository;
    @Mock
    private PmCalendarRepository calendarRepository;
    @Mock
    private PmResourceScope resourceScope;

    @InjectMocks
    private PmResourceApplicationService service;

    @Test
    void capacityPut_userId缺失拒绝() {
        PmCapacity cmd = new PmCapacity();
        cmd.setWeeklyHours(BigDecimal.valueOf(40));
        ServiceException e = assertThrows(ServiceException.class, () -> service.capacityPut(cmd));
        assertEquals("userId 不能为空", e.getMessage());
        verify(capacityRepository, never()).insert(any());
    }

    @Test
    void capacityPut_周工时越界拒绝() {
        PmCapacity cmd = new PmCapacity();
        cmd.setUserId(2L);
        cmd.setWeeklyHours(new BigDecimal("0.5"));
        ServiceException e = assertThrows(ServiceException.class, () -> service.capacityPut(cmd));
        assertEquals("周工时必须在 1–80 之间", e.getMessage());

        cmd.setWeeklyHours(BigDecimal.valueOf(81));
        assertEquals("周工时必须在 1–80 之间",
                assertThrows(ServiceException.class, () -> service.capacityPut(cmd)).getMessage());
    }

    @Test
    void leavePost_成员或日期缺失拒绝() {
        PmLeave cmd = new PmLeave();
        cmd.setHours(BigDecimal.ONE);
        ServiceException e = assertThrows(ServiceException.class, () -> service.leavePost(cmd));
        assertEquals("成员与请假日期不能为空", e.getMessage());
        verify(leaveRepository, never()).insert(any());
    }

    @Test
    void leavePost_小时数越界拒绝() {
        PmLeave cmd = new PmLeave();
        cmd.setUserId(2L);
        cmd.setLeaveDate(LocalDate.of(2026, 2, 1));
        cmd.setHours(BigDecimal.valueOf(25));
        ServiceException e = assertThrows(ServiceException.class, () -> service.leavePost(cmd));
        assertEquals("请假小时数必须在 0–24 之间", e.getMessage());
    }

    @Test
    void leaveList_开始晚于结束拒绝() {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.leaveList(null, "2026-02-02", "2026-02-01"));
        assertEquals("开始日期不能晚于结束日期", e.getMessage());
    }

    @Test
    void leaveList_日期格式错误文案逐字不变() {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.leaveList(null, "2026/02/02", null));
        assertEquals("日期格式错误（应为 yyyy-MM-dd）：2026/02/02", e.getMessage());
    }

    @Test
    void leaveDelete_空清单拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.leaveDelete(List.of()));
        assertEquals("请选择要删除的请假记录", e.getMessage());
    }
}