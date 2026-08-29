package org.flowengine.common.websocket.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.websocket.config.properties.WebSocketProperties;
import org.flowengine.common.websocket.dto.SessionMetadata;
import org.flowengine.common.websocket.holder.WebSocketSessionHolder;
import org.flowengine.common.websocket.limiter.WebSocketConnectionLimiter;
import org.flowengine.common.websocket.monitor.WebSocketMonitor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.PingMessage;

import java.util.List;

/**
 * WebSocket 心跳检测和超时清理定时任务
 * 20250515-陈伟华-增强：主动发送 Ping + 超时清理
 *
 * @author zendwang
 */
@Slf4j
@Component
@ConditionalOnProperty(value = "websocket.enabled", havingValue = "true")
@RequiredArgsConstructor
public class WebSocketHeartbeatTask {

    private final WebSocketProperties webSocketProperties;

    /**
     * 主动发送 Ping 心跳（每 30 秒执行一次）
     * 20250515-陈伟华-新增：服务端主动发送 Ping，检测客户端存活
     */
    @Scheduled(fixedRate = 30000)
    public void sendHeartbeat() {
        try {
            int sentCount = 0;
            for (Long userId : WebSocketSessionHolder.getSessionsAll()) {
                List<SessionMetadata> metadataList = WebSocketSessionHolder.getSessionMetadataForUser(userId);
                for (SessionMetadata metadata : metadataList) {
                    if (metadata.getSession().isOpen()) {
                        try {
                            metadata.getSession().sendMessage(new PingMessage());
                            sentCount++;
                        } catch (Exception e) {
                            log.warn("发送心跳失败: userId={}, error={}", userId, e.getMessage());
                        }
                    }
                }
            }
            if (sentCount > 0) {
                log.debug("WebSocket 心跳发送完成，发送数: {}", sentCount);
            }
        } catch (Exception e) {
            log.error("WebSocket 心跳发送异常", e);
        }
    }

    /**
     * 定时清理超时连接（每分钟执行一次）
     * 20250515-陈伟华-增强：同时清理限流器过期数据
     */
    @Scheduled(fixedRate = 60000)
    public void cleanTimeoutSessions() {
        try {
            int timeout = webSocketProperties.getConnectionTimeout();
            int cleaned = WebSocketSessionHolder.cleanTimeoutSessions(timeout);
            if (cleaned > 0) {
                log.info("WebSocket 超时清理完成，清理连接数: {}", cleaned);
            }
            
            // 清理限流器过期数据
            WebSocketConnectionLimiter.cleanup();
            
            // 定期打印监控统计
            WebSocketMonitor.printStats();
        } catch (Exception e) {
            log.error("WebSocket 超时清理异常", e);
        }
    }
}
