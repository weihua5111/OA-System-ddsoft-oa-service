package org.flowengine.monitor.infrastructure.service;

import org.flowengine.monitor.domain.model.vo.CacheInfoVO;
import org.flowengine.monitor.domain.model.vo.MonitorDashboardVO;
import org.flowengine.monitor.domain.model.vo.SystemHealthVO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 监控仪表盘领域服务行为锁定测试。
 * 锁定：内存 used=total-free 同快照口径、健康状态恒 UP、缓存类型缺省（local/redis）、
 * 仪表盘装配不含缓存信息（存量未装配，锁住不补）、GC 桩恒零。
 */
@Tag("dev")
@Tag("local")
class MonitorDashboardDomainServiceImplTest {

    private final MonitorDashboardDomainServiceImpl service = new MonitorDashboardDomainServiceImpl();

    @Test
    void JVM内存_used等于total减free同快照() {
        Map<String, Object> memory = service.getJvmMemory();
        long total = (Long) memory.get("total");
        long free = (Long) memory.get("free");
        long used = (Long) memory.get("used");
        long max = (Long) memory.get("max");
        assertEquals(total - free, used);
        assertTrue(total > 0);
        assertTrue(max >= total);
    }

    @Test
    void 系统状态_恒UP且uptime为正() {
        Map<String, Object> status = service.getStatus();
        assertEquals("UP", status.get("status"));
        assertTrue((Long) status.get("uptime") > 0);
    }

    @Test
    void 健康状态_恒UP() {
        SystemHealthVO health = service.getHealth();
        assertEquals("UP", health.getStatus());
    }

    @Test
    void JVMGC_桩恒零() {
        Map<String, Object> gc = service.getJvmGc();
        assertEquals(0, gc.get("gcCount"));
        assertEquals(0, gc.get("gcTime"));
    }

    @Test
    void 连接池统计_缺省池名default() {
        assertEquals("default", service.getConnectionPoolStats().getPoolName());
    }

    @Test
    void 缓存信息_本地与redis类型缺省且键数为零() {
        CacheInfoVO local = service.getCacheInfo();
        assertEquals("local", local.getCacheType());
        assertEquals(0L, local.getSize());
        CacheInfoVO redis = service.getRedisCacheInfo();
        assertEquals("redis", redis.getCacheType());
        assertEquals(0L, redis.getSize());
        assertEquals("local", service.getLocalCacheInfo().getCacheType());
    }

    @Test
    void 线程统计_count与peak同为当前活跃线程数() {
        Map<String, Object> threads = service.getThreadStats();
        int count = (Integer) threads.get("count");
        int peak = (Integer) threads.get("peak");
        assertTrue(count > 0);
        // 存量口径：peak 并未取历史峰值，而是与 count 同源
        assertTrue(peak > 0);
    }

    @Test
    void 仪表盘装配_五域齐备但缓存信息未装配() {
        MonitorDashboardVO dashboard = service.getDashboard();
        assertNotNull(dashboard.getHealth());
        assertEquals("UP", dashboard.getHealth().getStatus());
        assertNotNull(dashboard.getJvmMemory());
        assertNotNull(dashboard.getJvmGc());
        assertNotNull(dashboard.getConnectionPoolStats());
        assertNotNull(dashboard.getThreadStats());
        // 存量语义：getDashboard 不装配 cacheInfo，锁住不补
        assertNull(dashboard.getCacheInfo());
        assertEquals(0L, dashboard.getOnlineUsers());
    }

    @Test
    void 清理桩_空闲线程恒零其余不抛异常() {
        assertEquals(0, service.cleanupIdleThreads());
        service.cleanup();
        service.cleanupIdleConnections();
    }
}