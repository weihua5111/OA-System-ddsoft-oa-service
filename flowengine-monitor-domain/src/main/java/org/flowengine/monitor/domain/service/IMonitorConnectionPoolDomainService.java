package org.flowengine.monitor.domain.service;

import org.flowengine.monitor.domain.model.vo.ConnectionPoolStatsVO;

import java.util.List;

/**
 * 连接池监控领域服务接口
 *
 * @author 陈伟华
 */
public interface IMonitorConnectionPoolDomainService {

    List<ConnectionPoolStatsVO> getStats();

    ConnectionPoolStatsVO getStatsByName(String poolName);

    String cleanup();

    String cleanupByName(String poolName);
}
