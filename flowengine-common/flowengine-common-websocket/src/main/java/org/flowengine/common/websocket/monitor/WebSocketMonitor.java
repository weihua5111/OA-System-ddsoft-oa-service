package org.flowengine.common.websocket.monitor;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.atomic.AtomicLong;

/**
 * WebSocket 监控统计
 * 20250515-陈伟华-新增：提供连接、消息、异常等统计数据
 *
 * @author ChenWeihua
 */
@Slf4j
public class WebSocketMonitor {

    private static final WebSocketStats STATS = new WebSocketStats();

    /**
     * 记录连接建立
     */
    public static void recordConnect() {
        STATS.totalConnections.incrementAndGet();
        STATS.currentConnections.incrementAndGet();
    }

    /**
     * 记录连接断开
     */
    public static void recordDisconnect() {
        STATS.currentConnections.decrementAndGet();
    }

    /**
     * 记录消息发送
     */
    public static void recordMessageSent() {
        STATS.messagesSent.incrementAndGet();
    }

    /**
     * 记录消息接收
     */
    public static void recordMessageReceived() {
        STATS.messagesReceived.incrementAndGet();
    }

    /**
     * 记录发送失败
     */
    public static void recordSendFailure() {
        STATS.sendFailures.incrementAndGet();
    }

    /**
     * 记录传输错误
     */
    public static void recordTransportError() {
        STATS.transportErrors.incrementAndGet();
    }

    /**
     * 记录心跳超时
     */
    public static void recordHeartbeatTimeout() {
        STATS.heartbeatTimeouts.incrementAndGet();
    }

    /**
     * 记录限流拒绝
     */
    public static void recordRateLimitRejection() {
        STATS.rateLimitRejections.incrementAndGet();
    }

    /**
     * 获取统计数据
     */
    public static WebSocketStats getStats() {
        return STATS;
    }

    /**
     * 重置统计数据（仅重置累计值，不重置当前连接数）
     */
    public static void resetStats() {
        STATS.totalConnections.set(0);
        STATS.messagesSent.set(0);
        STATS.messagesReceived.set(0);
        STATS.sendFailures.set(0);
        STATS.transportErrors.set(0);
        STATS.heartbeatTimeouts.set(0);
        STATS.rateLimitRejections.set(0);
        log.info("WebSocket 统计数据已重置");
    }

    /**
     * 打印统计信息
     */
    public static void printStats() {
        log.info("WebSocket 统计信息: {}", STATS);
    }

    /**
     * 统计数据模型
     */
    @Data
    public static class WebSocketStats {
        /** 当前连接数 */
        private final AtomicLong currentConnections = new AtomicLong(0);
        
        /** 累计连接数 */
        private final AtomicLong totalConnections = new AtomicLong(0);
        
        /** 发送消息数 */
        private final AtomicLong messagesSent = new AtomicLong(0);
        
        /** 接收消息数 */
        private final AtomicLong messagesReceived = new AtomicLong(0);
        
        /** 发送失败数 */
        private final AtomicLong sendFailures = new AtomicLong(0);
        
        /** 传输错误数 */
        private final AtomicLong transportErrors = new AtomicLong(0);
        
        /** 心跳超时数 */
        private final AtomicLong heartbeatTimeouts = new AtomicLong(0);
        
        /** 限流拒绝数 */
        private final AtomicLong rateLimitRejections = new AtomicLong(0);

        @Override
        public String toString() {
            return String.format(
                "current=%d, total=%d, sent=%d, received=%d, sendFail=%d, transportErr=%d, heartbeatTimeout=%d, rateLimitReject=%d",
                currentConnections.get(),
                totalConnections.get(),
                messagesSent.get(),
                messagesReceived.get(),
                sendFailures.get(),
                transportErrors.get(),
                heartbeatTimeouts.get(),
                rateLimitRejections.get()
            );
        }
    }
}
