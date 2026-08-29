package org.flowengine.monitor.infrastructure.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.websocket.holder.WebSocketSessionHolder;
import org.flowengine.common.websocket.monitor.WebSocketMonitor;
import org.flowengine.monitor.domain.model.vo.WebSocketStatsVO;
import org.flowengine.monitor.domain.service.IMonitorWebSocketDomainService;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * WebSocket监控领域服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorWebSocketDomainServiceImpl implements IMonitorWebSocketDomainService {

    /**
     * 每分钟连接计数器（用于统计每分钟连接次数）
     */
    private static final Map<String, AtomicLong> MINUTE_COUNTERS = new ConcurrentHashMap<>();

    @Override
    public WebSocketStatsVO getStats() {
        WebSocketMonitor.WebSocketStats stats = WebSocketMonitor.getStats();
        Set<Long> onlineUsers = WebSocketSessionHolder.getSessionsAll();

        WebSocketStatsVO vo = new WebSocketStatsVO();
        vo.setTotalConnections(stats.getTotalConnections().get());
        vo.setActiveConnections(stats.getCurrentConnections().get());
        vo.setIdleConnections(0);
        vo.setMaxConnections(0);
        vo.setMessagesSent(stats.getMessagesSent().get());
        vo.setMessagesReceived(stats.getMessagesReceived().get());
        vo.setErrorCount(stats.getSendFailures().get() + stats.getTransportErrors().get());

        // 计算限流配置当前使用量
        // 单用户最大连接数（取当前最大用户连接数）
        int maxUserConnections = 0;
        for (Long userId : onlineUsers) {
            int userConnCount = WebSocketSessionHolder.getSessionsForUser(userId).size();
            if (userConnCount > maxUserConnections) {
                maxUserConnections = userConnCount;
            }
        }
        vo.setCurrentUserConnections(maxUserConnections);

        // 单IP最大连接数（简化：取当前总连接数）
        vo.setCurrentIpConnections(stats.getCurrentConnections().get());

        // 每分钟连接次数
        vo.setConnectionsPerMinute(getMinuteConnectionCount());

        return vo;
    }

    /**
     * 获取每分钟连接次数
     */
    private long getMinuteConnectionCount() {
        String currentMinute = String.valueOf(System.currentTimeMillis() / 60000);
        AtomicLong counter = MINUTE_COUNTERS.get(currentMinute);
        return counter != null ? counter.get() : 0;
    }

    /**
     * 记录连接（供WebSocket连接时调用）
     */
    public static void recordConnection() {
        String currentMinute = String.valueOf(System.currentTimeMillis() / 60000);
        MINUTE_COUNTERS.computeIfAbsent(currentMinute, k -> new AtomicLong(0)).incrementAndGet();
        // 清理过期计数器
        MINUTE_COUNTERS.keySet().removeIf(key -> !key.equals(currentMinute));
    }

    @Override
    public String cleanup() {
        int cleaned = org.flowengine.common.websocket.holder.WebSocketSessionHolder.cleanTimeoutSessions(0);
        log.info("WebSocket cleanup all connections, cleaned: {}", cleaned);
        return "Cleanup completed, cleaned: " + cleaned;
    }

    @Override
    public String cleanupByUserId(Long userId) {
        var sessions = org.flowengine.common.websocket.holder.WebSocketSessionHolder.getSessionMetadataForUser(userId);
        int count = 0;
        for (var metadata : sessions) {
            try {
                if (metadata.getSession().isOpen()) {
                    metadata.getSession().close(org.springframework.web.socket.CloseStatus.GOING_AWAY);
                    count++;
                }
            } catch (Exception e) {
                log.warn("Close session failed: {}", e.getMessage());
            }
        }
        log.info("WebSocket cleanup by userId: {}, cleaned: {}", userId, count);
        return "Cleanup completed for user: " + userId + ", cleaned: " + count;
    }

    @Override
    public int cleanupIdleConnections(long idleTimeoutSeconds) {
        int cleaned = WebSocketSessionHolder.cleanTimeoutSessions((int) idleTimeoutSeconds);
        log.info("WebSocket cleanup idle connections: {} seconds, cleaned: {}", idleTimeoutSeconds, cleaned);
        return cleaned;
    }
}