package org.flowengine.application.monitor.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.monitor.service.IMonitorConnectionPoolAppService;
import org.flowengine.monitor.domain.model.vo.ConnectionPoolStatsVO;
import org.flowengine.monitor.domain.service.IMonitorConnectionPoolDomainService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 连接池监控应用服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorConnectionPoolAppServiceImpl implements IMonitorConnectionPoolAppService {

    private final IMonitorConnectionPoolDomainService connectionPoolService;

    @Override
    public List<ConnectionPoolStatsVO> getStats() {
        return connectionPoolService.getStats();
    }

    @Override
    public ConnectionPoolStatsVO getStatsByName(String poolName) {
        return connectionPoolService.getStatsByName(poolName);
    }

    @Override
    public String cleanup() {
        return connectionPoolService.cleanup();
    }

    @Override
    public String cleanupByName(String poolName) {
        return connectionPoolService.cleanupByName(poolName);
    }
}
