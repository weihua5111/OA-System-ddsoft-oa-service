package org.flowengine.monitor.infrastructure.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.monitor.domain.model.vo.ConnectionPoolStatsVO;
import org.flowengine.monitor.domain.service.IMonitorConnectionPoolDomainService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 连接池监控领域服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorConnectionPoolDomainServiceImpl implements IMonitorConnectionPoolDomainService {

    @Override
    public List<ConnectionPoolStatsVO> getStats() {
        return List.of();
    }

    @Override
    public ConnectionPoolStatsVO getStatsByName(String poolName) {
        ConnectionPoolStatsVO vo = new ConnectionPoolStatsVO();
        vo.setPoolName(poolName);
        return vo;
    }

    @Override
    public String cleanup() {
        log.info("Connection pool cleanup all");
        return "Cleanup completed";
    }

    @Override
    public String cleanupByName(String poolName) {
        log.info("Connection pool cleanup: {}", poolName);
        return "Cleanup completed for pool: " + poolName;
    }
}