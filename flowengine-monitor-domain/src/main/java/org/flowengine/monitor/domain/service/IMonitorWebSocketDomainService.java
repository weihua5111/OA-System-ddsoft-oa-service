package org.flowengine.monitor.domain.service;

import org.flowengine.monitor.domain.model.vo.WebSocketStatsVO;

/**
 * WebSocket监控领域服务接口
 *
 * @author 陈伟华
 */
public interface IMonitorWebSocketDomainService {

    WebSocketStatsVO getStats();

    String cleanup();

    String cleanupByUserId(Long userId);

    int cleanupIdleConnections(long idleTimeoutSeconds);
}
