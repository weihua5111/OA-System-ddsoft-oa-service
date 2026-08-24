package org.flowengine.application.monitor.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.monitor.service.IMonitorDashboardAppService;
import org.flowengine.monitor.domain.model.vo.CacheInfoVO;
import org.flowengine.monitor.domain.model.vo.ConnectionPoolStatsVO;
import org.flowengine.monitor.domain.model.vo.MonitorDashboardVO;
import org.flowengine.monitor.domain.model.vo.SystemHealthVO;
import org.flowengine.monitor.domain.service.IMonitorDashboardDomainService;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 监控仪表盘应用服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorDashboardAppServiceImpl implements IMonitorDashboardAppService {

    private final IMonitorDashboardDomainService monitorDashboardService;

    @Override
    public MonitorDashboardVO getDashboard() {
        return monitorDashboardService.getDashboard();
    }

    @Override
    public Map<String, Object> getStatus() {
        return monitorDashboardService.getStatus();
    }

    @Override
    public SystemHealthVO getHealth() {
        return monitorDashboardService.getHealth();
    }

    @Override
    public Map<String, Object> getJvmMemory() {
        return monitorDashboardService.getJvmMemory();
    }

    @Override
    public Map<String, Object> getJvmGc() {
        return monitorDashboardService.getJvmGc();
    }

    @Override
    public ConnectionPoolStatsVO getConnectionPoolStats() {
        return monitorDashboardService.getConnectionPoolStats();
    }

    @Override
    public Map<String, Object> getThreadStats() {
        return monitorDashboardService.getThreadStats();
    }

    @Override
    public CacheInfoVO getCacheInfo() {
        return monitorDashboardService.getCacheInfo();
    }

    @Override
    public CacheInfoVO getRedisCacheInfo() {
        return monitorDashboardService.getRedisCacheInfo();
    }

    @Override
    public CacheInfoVO getLocalCacheInfo() {
        return monitorDashboardService.getLocalCacheInfo();
    }

    @Override
    public void cleanup() {
        monitorDashboardService.cleanup();
    }

    @Override
    public int cleanupIdleThreads() {
        return monitorDashboardService.cleanupIdleThreads();
    }

    @Override
    public void cleanupIdleConnections() {
        monitorDashboardService.cleanupIdleConnections();
    }
}
