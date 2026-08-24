package org.flowengine.application.monitor.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.monitor.service.IMonitorWebSocketAppService;
import org.flowengine.monitor.domain.model.vo.WebSocketStatsVO;
import org.flowengine.monitor.domain.service.IMonitorWebSocketDomainService;
import org.springframework.stereotype.Service;

/**
 * WebSocket监控应用服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorWebSocketAppServiceImpl implements IMonitorWebSocketAppService {

    private final IMonitorWebSocketDomainService webSocketService;

    @Override
    public WebSocketStatsVO getStats() {
        return webSocketService.getStats();
    }

    @Override
    public String cleanup() {
        return webSocketService.cleanup();
    }

    @Override
    public String cleanupByUserId(Long userId) {
        return webSocketService.cleanupByUserId(userId);
    }

    @Override
    public int cleanupIdleConnections(long idleTimeoutSeconds) {
        return webSocketService.cleanupIdleConnections(idleTimeoutSeconds);
    }
}
