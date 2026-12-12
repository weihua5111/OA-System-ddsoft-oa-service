package org.flowengine.monitor.infrastructure.service;

import org.flowengine.monitor.domain.model.vo.ConnectionPoolStatsVO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 连接池监控领域服务行为锁定测试。
 * 当前为待实现桩：锁定统计恒空、按名查询仅回显池名其余缺省、清理文案逐字。
 */
@Tag("dev")
@Tag("local")
class MonitorConnectionPoolDomainServiceImplTest {

    private final MonitorConnectionPoolDomainServiceImpl service = new MonitorConnectionPoolDomainServiceImpl();

    @Test
    void 统计_桩恒空列表() {
        assertTrue(service.getStats().isEmpty());
    }

    @Test
    void 按名查询_仅回显池名其余缺省() {
        ConnectionPoolStatsVO vo = service.getStatsByName("HikariPool-1");
        assertEquals("HikariPool-1", vo.getPoolName());
        assertNull(vo.getPoolType());
        assertEquals(0, vo.getMaxPoolSize());
        assertEquals(0, vo.getActiveConnections());
    }

    @Test
    void 清理全部_文案逐字() {
        assertEquals("Cleanup completed", service.cleanup());
    }

    @Test
    void 按名清理_文案含池名逐字() {
        assertEquals("Cleanup completed for pool: HikariPool-1", service.cleanupByName("HikariPool-1"));
    }
}