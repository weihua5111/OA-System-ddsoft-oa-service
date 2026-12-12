package org.flowengine.application.monitor.service.impl;

import org.flowengine.monitor.domain.service.IMonitorAlertDomainService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/**
 * 监控告警应用服务行为锁定测试。
 * 锁定：领域布尔结果到影响行数的换算口径（true→1 false→0）、批量忽略直接透传条数。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class MonitorAlertAppServiceImplTest {

    @Mock
    private IMonitorAlertDomainService monitorAlertService;

    @InjectMocks
    private MonitorAlertAppServiceImpl service;

    @Test
    void 写操作_领域成功换算为1() {
        when(monitorAlertService.createAlert(null)).thenReturn(true);
        when(monitorAlertService.updateAlert(null)).thenReturn(true);
        when(monitorAlertService.deleteAlert(1L)).thenReturn(true);
        when(monitorAlertService.ignoreAlert(1L, "误报")).thenReturn(true);
        when(monitorAlertService.enableAlert(1L)).thenReturn(true);
        when(monitorAlertService.disableAlert(1L)).thenReturn(true);

        assertEquals(1, service.createAlert(null));
        assertEquals(1, service.updateAlert(null));
        assertEquals(1, service.deleteAlert(1L));
        assertEquals(1, service.ignoreAlert(1L, "误报"));
        assertEquals(1, service.enableAlert(1L));
        assertEquals(1, service.disableAlert(1L));
    }

    @Test
    void 写操作_领域失败换算为0() {
        when(monitorAlertService.createAlert(null)).thenReturn(false);
        when(monitorAlertService.updateAlert(null)).thenReturn(false);
        when(monitorAlertService.deleteAlert(1L)).thenReturn(false);
        when(monitorAlertService.ignoreAlert(1L, "误报")).thenReturn(false);
        when(monitorAlertService.enableAlert(1L)).thenReturn(false);
        when(monitorAlertService.disableAlert(1L)).thenReturn(false);

        assertEquals(0, service.createAlert(null));
        assertEquals(0, service.updateAlert(null));
        assertEquals(0, service.deleteAlert(1L));
        assertEquals(0, service.ignoreAlert(1L, "误报"));
        assertEquals(0, service.enableAlert(1L));
        assertEquals(0, service.disableAlert(1L));
    }

    @Test
    void 批量忽略_条数直接透传不做布尔换算() {
        List<Long> ids = List.of(1L, 2L, 3L);
        when(monitorAlertService.batchIgnoreAlerts(ids, "误报")).thenReturn(2);
        assertEquals(2, service.batchIgnoreAlerts(ids, "误报"));
    }
}