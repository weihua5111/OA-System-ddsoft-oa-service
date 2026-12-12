package org.flowengine.monitor.infrastructure.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 监控告警领域服务行为锁定测试。
 * 当前实现为待实现桩：锁定批量忽略按入参条数、写操作恒成功、查询恒空的现状，
 * 后续实现落地时这些用例是行为变化的显式信号。
 */
@Tag("dev")
@Tag("local")
class MonitorAlertDomainServiceImplTest {

    private final MonitorAlertDomainServiceImpl service = new MonitorAlertDomainServiceImpl();

    @Test
    void 批量忽略_返回入参条数() {
        assertEquals(3, service.batchIgnoreAlerts(List.of(1L, 2L, 3L), "误报"));
        assertEquals(0, service.batchIgnoreAlerts(List.of(), "误报"));
    }

    @Test
    void 写操作桩_恒返回成功() {
        assertTrue(service.createAlert(new Object()));
        assertTrue(service.updateAlert(new Object()));
        assertTrue(service.deleteAlert(1L));
        assertTrue(service.ignoreAlert(1L, "误报"));
        assertTrue(service.enableAlert(1L));
        assertTrue(service.disableAlert(1L));
    }

    @Test
    void 查询桩_列表为空对象为null() {
        assertTrue(service.list(new Object()).isEmpty());
        assertTrue(service.getAlertHistory(1L).isEmpty());
        assertTrue(service.getActiveAlerts().isEmpty());
        assertNull(service.getById(1L));
    }

    @Test
    void 触发检测_桩不抛异常() {
        assertDoesNotThrow(service::triggerDetection);
    }
}