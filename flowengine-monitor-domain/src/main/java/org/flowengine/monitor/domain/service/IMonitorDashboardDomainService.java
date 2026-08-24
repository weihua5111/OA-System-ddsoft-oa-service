package org.flowengine.monitor.domain.service;

import org.flowengine.monitor.domain.model.vo.CacheInfoVO;
import org.flowengine.monitor.domain.model.vo.ConnectionPoolStatsVO;
import org.flowengine.monitor.domain.model.vo.MonitorDashboardVO;
import org.flowengine.monitor.domain.model.vo.SystemHealthVO;

import java.util.Map;

/**
 * 监控仪表盘领域服务接口
 *
 * @author 陈伟华
 */
public interface IMonitorDashboardDomainService {

    MonitorDashboardVO getDashboard();

    Map<String, Object> getStatus();

    SystemHealthVO getHealth();

    Map<String, Object> getJvmMemory();

    Map<String, Object> getJvmGc();

    ConnectionPoolStatsVO getConnectionPoolStats();

    Map<String, Object> getThreadStats();

    CacheInfoVO getCacheInfo();

    CacheInfoVO getRedisCacheInfo();

    CacheInfoVO getLocalCacheInfo();

    void cleanup();

    int cleanupIdleThreads();

    void cleanupIdleConnections();
}
