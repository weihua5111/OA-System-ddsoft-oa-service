package org.flowengine.monitor.infrastructure.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 监控日志领域服务行为锁定测试。
 * 锁定：日志类型字典的键序与文案（与实体注释口径不一致属存量语义，锁住不修）、
 * 待实现桩的当前返回口径（删除按入参条数、强退恒1、清理恒0）。
 */
@Tag("dev")
@Tag("local")
class MonitorLogDomainServiceImplTest {

    private final MonitorLogDomainServiceImpl service = new MonitorLogDomainServiceImpl();

    @Test
    void 日志类型字典_键序与文案逐字() {
        Map<Integer, String> types = service.getLogTypes();
        assertEquals(List.of(1, 2, 3, 4), List.copyOf(types.keySet()));
        assertEquals("操作日志", types.get(1));
        assertEquals("登录日志", types.get(2));
        assertEquals("异常日志", types.get(3));
        assertEquals("审计日志", types.get(4));
    }

    @Test
    void 删除日志_返回入参条数() {
        assertEquals(3, service.deleteLogs(List.of(1L, 2L, 3L)));
        assertEquals(0, service.deleteLogs(List.of()));
    }

    @Test
    void 强制退出_单会话恒1批量按条数() {
        assertEquals(1, service.forceLogout("s1"));
        assertEquals(2, service.batchForceLogout(List.of("s1", "s2")));
    }

    @Test
    void 清理日志_桩恒返回0() {
        assertEquals(0, service.cleanLogs(30));
    }

    @Test
    void 查询桩_列表为空对象为null内容空串() {
        assertTrue(service.list(new Object()).isEmpty());
        assertTrue(service.listOperLogs(new Object()).isEmpty());
        assertTrue(service.getLogFiles().isEmpty());
        assertTrue(service.listOnlineUsers().isEmpty());
        assertNull(service.getById(1L));
        assertNull(service.getOperLogById(1L));
        assertNull(service.downloadLog(1L));
        assertNull(service.getOnlineUserBySessionId("s1"));
        assertEquals("", service.getLogContent("a.log"));
    }

    @Test
    void 日志类型字典_每次调用返回新实例() {
        assertNotNull(service.getLogTypes());
        assertTrue(service.getLogTypes() != service.getLogTypes());
    }
}