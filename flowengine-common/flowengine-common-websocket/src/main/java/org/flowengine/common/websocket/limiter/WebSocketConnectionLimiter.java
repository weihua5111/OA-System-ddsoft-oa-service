package org.flowengine.common.websocket.limiter;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * WebSocket 连接限流器
 * 20250515-陈伟华-新增：防止恶意连接、DDoS 攻击
 * 20250609-优化：支持动态配置
 * 
 * 功能说明：
 * 1. 限制单个用户的连接数
 * 2. 限制单个 IP 的连接数
 * 3. 限制全局连接数
 * 4. 限制连接频率（防止频繁重连）
 *
 * @author ChenWeihua
 */
@Slf4j
public class WebSocketConnectionLimiter {

    /** 全局最大连接数 */
    private static volatile int MAX_GLOBAL_CONNECTIONS = 10000;

    /** 单个用户最大连接数 */
    private static volatile int MAX_USER_CONNECTIONS = 10;

    /** 单个 IP 最大连接数 */
    private static volatile int MAX_IP_CONNECTIONS = 20;

    /** 连接频率限制：每分钟最多连接次数 */
    private static volatile int MAX_CONNECTIONS_PER_MINUTE = 10;

    /** 全局连接计数 */
    private static final AtomicInteger globalConnectionCount = new AtomicInteger(0);

    /** 用户连接计数：userId -> count */
    private static final ConcurrentHashMap<Long, AtomicInteger> userConnectionCount = new ConcurrentHashMap<>();

    /** IP 连接计数：ip -> count */
    private static final ConcurrentHashMap<String, AtomicInteger> ipConnectionCount = new ConcurrentHashMap<>();

    /** 连接频率记录：userId -> 最近连接时间戳列表 */
    private static final ConcurrentHashMap<Long, java.util.Queue<Long>> connectionRateLimit = new ConcurrentHashMap<>();

    /**
     * 检查是否允许建立连接
     */
    public static boolean allowConnection(Long userId, String ip) {
        // 1. 检查全局连接数
        if (globalConnectionCount.get() >= MAX_GLOBAL_CONNECTIONS) {
            log.warn("[Limiter] 全局连接数已达上限: {}", MAX_GLOBAL_CONNECTIONS);
            return false;
        }

        // 2. 检查用户连接数
        AtomicInteger userCount = userConnectionCount.computeIfAbsent(userId, k -> new AtomicInteger(0));
        if (userCount.get() >= MAX_USER_CONNECTIONS) {
            log.warn("[Limiter] 用户连接数已达上限: userId={}, count={}", userId, MAX_USER_CONNECTIONS);
            return false;
        }

        // 3. 检查 IP 连接数
        if (ip != null && !ip.isBlank()) {
            AtomicInteger ipCount = ipConnectionCount.computeIfAbsent(ip, k -> new AtomicInteger(0));
            if (ipCount.get() >= MAX_IP_CONNECTIONS) {
                log.warn("[Limiter] IP 连接数已达上限: ip={}, count={}", ip, MAX_IP_CONNECTIONS);
                return false;
            }
        }

        // 4. 检查连接频率
        if (!checkConnectionRate(userId)) {
            log.warn("[Limiter] 用户连接频率过高: userId={}", userId);
            return false;
        }

        return true;
    }

    /**
     * 检查连接频率
     */
    private static boolean checkConnectionRate(Long userId) {
        long now = System.currentTimeMillis();
        java.util.Queue<Long> timestamps = connectionRateLimit.computeIfAbsent(
                userId, 
                k -> new java.util.concurrent.ConcurrentLinkedQueue<>()
        );

        // 移除 1 分钟前的记录
        timestamps.removeIf(ts -> now - ts > 60000);

        // 检查是否超过频率限制
        if (timestamps.size() >= MAX_CONNECTIONS_PER_MINUTE) {
            return false;
        }

        // 记录本次连接
        timestamps.offer(now);
        return true;
    }

    /**
     * 连接建立成功，增加计数
     */
    public static void onConnectionEstablished(Long userId, String ip) {
        globalConnectionCount.incrementAndGet();
        userConnectionCount.computeIfAbsent(userId, k -> new AtomicInteger(0)).incrementAndGet();
        if (ip != null && !ip.isBlank()) {
            ipConnectionCount.computeIfAbsent(ip, k -> new AtomicInteger(0)).incrementAndGet();
        }
        log.debug("[Limiter] 连接建立: userId={}, ip={}, global={}, user={}, ip={}", 
                userId, ip, globalConnectionCount.get(), 
                userConnectionCount.get(userId).get(), 
                ip != null ? ipConnectionCount.get(ip).get() : 0);
    }

    /**
     * 连接关闭，减少计数
     */
    public static void onConnectionClosed(Long userId, String ip) {
        globalConnectionCount.decrementAndGet();

        AtomicInteger userCount = userConnectionCount.get(userId);
        if (userCount != null) {
            int count = userCount.decrementAndGet();
            if (count <= 0) {
                userConnectionCount.remove(userId);
            }
        }

        if (ip != null && !ip.isBlank()) {
            AtomicInteger ipCount = ipConnectionCount.get(ip);
            if (ipCount != null) {
                int count = ipCount.decrementAndGet();
                if (count <= 0) {
                    ipConnectionCount.remove(ip);
                }
            }
        }

        log.debug("[Limiter] 连接关闭: userId={}, ip={}, global={}", userId, ip, globalConnectionCount.get());
    }

    /**
     * 获取统计信息
     */
    public static String getStats() {
        return String.format("global=%d/%d, users=%d, ips=%d", 
                globalConnectionCount.get(), MAX_GLOBAL_CONNECTIONS,
                userConnectionCount.size(), ipConnectionCount.size());
    }

    /**
     * 清理过期数据（定时任务调用）
     */
    public static void cleanup() {
        long now = System.currentTimeMillis();
        connectionRateLimit.entrySet().removeIf(entry -> {
            entry.getValue().removeIf(ts -> now - ts > 60000);
            return entry.getValue().isEmpty();
        });
    }

    /**
     * 更新配置值（供配置页面调用）
     */
    public static void updateConfig(String configKey, int value) {
        switch (configKey) {
            case "websocket.max_global_connections" -> MAX_GLOBAL_CONNECTIONS = value;
            case "websocket.max_user_connections" -> MAX_USER_CONNECTIONS = value;
            case "websocket.max_ip_connections" -> MAX_IP_CONNECTIONS = value;
            case "websocket.max_connections_per_minute" -> MAX_CONNECTIONS_PER_MINUTE = value;
            default -> log.warn("[Limiter] 未知配置键: {}", configKey);
        }
        log.info("[Limiter] 配置已更新: {} = {}", configKey, value);
    }

    /**
     * 批量更新配置（启动时或刷新缓存时调用）
     */
    public static void updateConfigs(int globalMax, int userMax, int ipMax, int rateLimit) {
        MAX_GLOBAL_CONNECTIONS = globalMax;
        MAX_USER_CONNECTIONS = userMax;
        MAX_IP_CONNECTIONS = ipMax;
        MAX_CONNECTIONS_PER_MINUTE = rateLimit;
        log.info("[Limiter] 批量配置已更新: global={}, user={}, ip={}, rate={}", 
                globalMax, userMax, ipMax, rateLimit);
    }

    /**
     * 获取当前配置值
     */
    public static int getMaxGlobalConnections() {
        return MAX_GLOBAL_CONNECTIONS;
    }

    public static int getMaxUserConnections() {
        return MAX_USER_CONNECTIONS;
    }

    public static int getMaxIpConnections() {
        return MAX_IP_CONNECTIONS;
    }

    public static int getMaxConnectionsPerMinute() {
        return MAX_CONNECTIONS_PER_MINUTE;
    }
}
