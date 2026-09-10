package org.flowengine.application.im.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 20260908-新增：启发式通道选择服务（非机器学习）
 * <p>
 * 20260911-修正：原「AI」表述易误导。实际为加权启发式评分 + 可选历史成功率修正。
 * 主发信走 {@code ImRealtimePushService} 三通道兜底；本服务主要用于：
 * <ul>
 *   <li>Transport 诊断/推荐接口；</li>
 *   <li>{@code ImMessageReliabilityService} 降级链（并回写 {@link #recordChannelResult}）。</li>
 * </ul>
 * 评分维度：网络延迟、连接成功率、带宽占用粗估、设备类型偏好、历史表现。
 *
 * @author AI-FlowEngine, 2026-09-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImSmartChannelSelector {
    
    // 20260908-新增：注入浏览器支持检测器
    private final ImBrowserSupportDetector browserDetector;

    /**
     * 通道类型枚举
     */
    public enum ChannelType {
        WEBSOCKET("WebSocket", 1.0, 50),      // 基础分1.0，目标延迟<50ms
        SSE("SSE", 0.8, 100),                 // 基础分0.8，目标延迟<100ms
        MQTT("MQTT", 0.9, 200),               // 基础分0.9，目标延迟<200ms
        LONG_POLLING("Long-Polling", 0.6, 500), // 基础分0.6，目标延迟<500ms
        POLLING("Polling", 0.4, 2000);        // 基础分0.4，目标延迟<2000ms

        private final String name;
        private final double baseScore;       // 基础评分
        private final int targetLatency;      // 目标延迟(ms)

        ChannelType(String name, double baseScore, int targetLatency) {
            this.name = name;
            this.baseScore = baseScore;
            this.targetLatency = targetLatency;
        }
    }

    /**
     * 设备类型枚举
     */
    public enum DeviceType {
        DESKTOP("Desktop", 1.0),    // 桌面设备，WebSocket优先
        MOBILE("Mobile", 0.8),      // 移动设备，MQTT优先
        TABLET("Tablet", 0.9),      // 平板设备，SSE优先
        IOT("IoT", 0.7),            // IoT设备，MQTT优先
        UNKNOWN("Unknown", 0.5);    // 未知设备

        private final String name;
        private final double webSocketPreference; // WebSocket偏好度

        DeviceType(String name, double webSocketPreference) {
            this.name = name;
            this.webSocketPreference = webSocketPreference;
        }
    }

    /**
     * 通道性能统计
     */
    private static class ChannelStats {
        private final AtomicLong successCount = new AtomicLong(0);
        private final AtomicLong failureCount = new AtomicLong(0);
        private final AtomicLong totalLatency = new AtomicLong(0);
        private volatile double currentLatency = 0.0;
        private volatile long lastUpdate = System.currentTimeMillis();

        public void recordSuccess(long latency) {
            successCount.incrementAndGet();
            totalLatency.addAndGet(latency);
            currentLatency = (double) totalLatency.get() / successCount.get();
            lastUpdate = System.currentTimeMillis();
        }

        public void recordFailure() {
            failureCount.incrementAndGet();
            lastUpdate = System.currentTimeMillis();
        }

        public double getSuccessRate() {
            long total = successCount.get() + failureCount.get();
            return total == 0 ? 0.0 : (double) successCount.get() / total;
        }

        public double getAverageLatency() {
            return currentLatency;
        }
    }

    /**
     * 用户设备信息
     */
    private static class UserDeviceInfo {
        private DeviceType deviceType = DeviceType.UNKNOWN;
        private String userAgent;
        private long lastUpdate = System.currentTimeMillis();

        public void updateDeviceType(String userAgent) {
            this.userAgent = userAgent;
            this.deviceType = detectDeviceType(userAgent);
            this.lastUpdate = System.currentTimeMillis();
        }

        private DeviceType detectDeviceType(String userAgent) {
            if (userAgent == null) return DeviceType.UNKNOWN;

            String ua = userAgent.toLowerCase();
            if (ua.contains("mobile") || ua.contains("android") || ua.contains("iphone")) {
                return DeviceType.MOBILE;
            } else if (ua.contains("tablet") || ua.contains("ipad")) {
                return DeviceType.TABLET;
            } else if (ua.contains("iot") || ua.contains("esp") || ua.contains("arduino")) {
                return DeviceType.IOT;
            } else if (ua.contains("windows") || ua.contains("macintosh") || ua.contains("linux")) {
                return DeviceType.DESKTOP;
            }
            return DeviceType.UNKNOWN;
        }
    }

    // 通道性能统计（全局）
    private final Map<ChannelType, ChannelStats> channelStats = new ConcurrentHashMap<>();

    // 用户设备信息缓存
    private final Map<String, UserDeviceInfo> userDevices = new ConcurrentHashMap<>();

    /**
     * 初始化通道统计
     */
    @jakarta.annotation.PostConstruct
    public void init() {
        for (ChannelType type : ChannelType.values()) {
            channelStats.put(type, new ChannelStats());
        }
        log.info("[SmartChannel] AI智能通道选择服务已初始化");
    }

    /**
     * 选择最佳通道
     *
     * @param userId 用户ID
     * @param userAgent 用户代理（用于设备识别）
     * @return 最佳通道类型
     */
    public ChannelType selectBestChannel(String userId, String userAgent) {
        // 20260908-新增：检测浏览器协议支持情况
        ImBrowserSupportDetector.ProtocolSupport protocolSupport = 
                browserDetector.detectProtocolSupport(userAgent);
        
        // 更新用户设备信息
        UserDeviceInfo deviceInfo = userDevices.computeIfAbsent(userId, k -> new UserDeviceInfo());
        deviceInfo.updateDeviceType(userAgent);

        // 计算各通道评分（仅考虑浏览器支持的协议）
        Map<ChannelType, Double> scores = new EnumMap<>(ChannelType.class);
        for (ChannelType type : ChannelType.values()) {
            // 20260908-新增：根据浏览器支持情况动态启用/禁用通道
            if (!isChannelSupportedByBrowser(type, protocolSupport)) {
                scores.put(type, 0.0); // 不支持的通道评分为0
                continue;
            }
            
            scores.put(type, calculateChannelScore(type, deviceInfo.deviceType));
        }

        // 选择评分最高的通道
        ChannelType bestChannel = scores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(ChannelType.WEBSOCKET);

        log.info("[SmartChannel] 用户{}浏览器支持: WS={}, SSE={}, MQTT={}, WebTransport={}, 推荐: {}, 最终选择: {}",
                userId, protocolSupport.isWebSocket(), protocolSupport.isSse(), 
                protocolSupport.isMqtt(), protocolSupport.isWebTransport(),
                protocolSupport.getRecommendedProtocol(), bestChannel.name);

        return bestChannel;
    }
    
    /**
     * 20260908-新增：检查通道是否被浏览器支持
     */
    private boolean isChannelSupportedByBrowser(ChannelType channelType, 
                                                  ImBrowserSupportDetector.ProtocolSupport protocolSupport) {
        switch (channelType) {
            case WEBSOCKET:
                return protocolSupport.isWebSocket();
            case SSE:
                return protocolSupport.isSse();
            case MQTT:
                return protocolSupport.isMqtt();
            case LONG_POLLING:
            case POLLING:
                return true; // 轮询总是支持
            default:
                return false;
        }
    }

    /**
     * 计算通道评分
     *
     * @param channelType 通道类型
     * @param deviceType 设备类型
     * @return 综合评分（0-1）
     */
    private double calculateChannelScore(ChannelType channelType, DeviceType deviceType) {
        ChannelStats stats = channelStats.get(channelType);
        double score = channelType.baseScore;

        // 1. 延迟评分（权重30%）
        double latencyScore = calculateLatencyScore(channelType, stats.getAverageLatency());
        score += latencyScore * 0.3;

        // 2. 成功率评分（权重25%）
        double successRateScore = stats.getSuccessRate();
        score += successRateScore * 0.25;

        // 3. 设备类型匹配度（权重15%）
        double deviceMatchScore = calculateDeviceMatchScore(channelType, deviceType);
        score += deviceMatchScore * 0.15;

        // 4. 历史表现评分（权重10%）
        double historyScore = calculateHistoryScore(stats);
        score += historyScore * 0.1;

        // 确保评分在0-1范围内
        return Math.max(0.0, Math.min(1.0, score));
    }

    /**
     * 计算延迟评分
     */
    private double calculateLatencyScore(ChannelType channelType, double currentLatency) {
        if (currentLatency == 0.0) return 1.0; // 无数据时给满分

        double ratio = currentLatency / channelType.targetLatency;
        if (ratio <= 1.0) return 1.0; // 达到目标延迟
        if (ratio <= 2.0) return 0.8; // 2倍内延迟
        if (ratio <= 5.0) return 0.5; // 5倍内延迟
        return 0.2; // 超过5倍延迟
    }

    /**
     * 计算设备匹配度评分
     */
    private double calculateDeviceMatchScore(ChannelType channelType, DeviceType deviceType) {
        // 移动设备优先MQTT
        if (deviceType == DeviceType.MOBILE && channelType == ChannelType.MQTT) {
            return 1.0;
        }
        // IoT设备优先MQTT
        if (deviceType == DeviceType.IOT && channelType == ChannelType.MQTT) {
            return 1.0;
        }
        // 桌面设备优先WebSocket
        if (deviceType == DeviceType.DESKTOP && channelType == ChannelType.WEBSOCKET) {
            return 1.0;
        }
        // 平板设备优先SSE
        if (deviceType == DeviceType.TABLET && channelType == ChannelType.SSE) {
            return 1.0;
        }
        return 0.5; // 默认匹配度
    }

    /**
     * 计算历史表现评分
     */
    private double calculateHistoryScore(ChannelStats stats) {
        long totalAttempts = stats.successCount.get() + stats.failureCount.get();
        if (totalAttempts < 10) return 0.5; // 数据不足时给中等分

        double successRate = stats.getSuccessRate();
        if (successRate >= 0.95) return 1.0;
        if (successRate >= 0.90) return 0.8;
        if (successRate >= 0.80) return 0.6;
        if (successRate >= 0.70) return 0.4;
        return 0.2;
    }

    /**
     * 记录通道使用结果（由 Reliability 降级链回写；统计仅进程内，重启丢失）
     */
    public void recordChannelResult(ChannelType channelType, boolean success, long latency) {
        ChannelStats stats = channelStats.get(channelType);
        if (success) {
            stats.recordSuccess(latency);
            log.debug("[SmartChannel] 通道{}成功，延迟: {}ms", channelType.name, latency);
        } else {
            stats.recordFailure();
            log.debug("[SmartChannel] 通道{}失败", channelType.name);
        }
    }

    /**
     * 获取通道统计信息
     */
    public Map<String, Object> getChannelStats() {
        Map<String, Object> result = new HashMap<>();
        result.put("algorithm", "heuristic");
        result.put("ai", false);
        result.put("scope", "local-process");
        Map<String, Object> channels = new HashMap<>();
        for (ChannelType type : ChannelType.values()) {
            ChannelStats stats = channelStats.get(type);
            Map<String, Object> channelInfo = new HashMap<>();
            channelInfo.put("successRate", stats.getSuccessRate());
            channelInfo.put("averageLatency", stats.getAverageLatency());
            channelInfo.put("successCount", stats.successCount.get());
            channelInfo.put("failureCount", stats.failureCount.get());
            channels.put(type.name(), channelInfo);
        }
        result.put("channels", channels);
        return result;
    }

    /**
     * 获取推荐通道（用于前端展示）
     */
    public List<Map<String, Object>> getRecommendedChannels(String userId, String userAgent) {
        List<Map<String, Object>> recommendations = new ArrayList<>();
        
        // 20260908-新增：检测浏览器协议支持情况
        ImBrowserSupportDetector.ProtocolSupport protocolSupport = 
                browserDetector.detectProtocolSupport(userAgent);
        
        // 按评分排序
        UserDeviceInfo deviceInfo = userDevices.computeIfAbsent(userId, k -> new UserDeviceInfo());
        deviceInfo.updateDeviceType(userAgent);

        Map<ChannelType, Double> scores = new EnumMap<>(ChannelType.class);
        for (ChannelType type : ChannelType.values()) {
            // 20260908-新增：根据浏览器支持情况动态启用/禁用通道
            if (!isChannelSupportedByBrowser(type, protocolSupport)) {
                scores.put(type, 0.0); // 不支持的通道评分为0
                continue;
            }
            
            scores.put(type, calculateChannelScore(type, deviceInfo.deviceType));
        }

        scores.entrySet().stream()
                .sorted(Map.Entry.<ChannelType, Double>comparingByValue().reversed())
                .forEach(entry -> {
                    Map<String, Object> channelInfo = new HashMap<>();
                    channelInfo.put("channel", entry.getKey().name());
                    channelInfo.put("score", entry.getValue());
                    channelInfo.put("reason", getChannelReason(entry.getKey(), deviceInfo.deviceType));
                    // 20260908-新增：添加浏览器支持状态
                    channelInfo.put("browserSupported", isChannelSupportedByBrowser(entry.getKey(), protocolSupport));
                    recommendations.add(channelInfo);
                });

        return recommendations;
    }

    /**
     * 获取通道推荐理由
     */
    private String getChannelReason(ChannelType channelType, DeviceType deviceType) {
        if (deviceType == DeviceType.MOBILE && channelType == ChannelType.MQTT) {
            return "移动设备推荐MQTT，弱网环境表现更好";
        }
        if (deviceType == DeviceType.DESKTOP && channelType == ChannelType.WEBSOCKET) {
            return "桌面设备推荐WebSocket，延迟最低";
        }
        if (deviceType == DeviceType.IOT && channelType == ChannelType.MQTT) {
            return "IoT设备推荐MQTT，专为弱网设计";
        }
        return "根据网络状况和历史表现智能选择";
    }

    /**
     * 20260908-新增：获取严格降级链（按优先级排序）
     * 降级顺序：WebTransport → WebSocket → SSE → MQTT → Long-Polling → Polling
     *
     * @param userAgent 用户代理
     * @return 严格降级链
     */
    public List<ChannelType> getStrictDegradationChain(String userAgent) {
        ImBrowserSupportDetector.ProtocolSupport protocolSupport = 
                browserDetector.detectProtocolSupport(userAgent);
        
        List<ChannelType> chain = new ArrayList<>();

        // 1. WebTransport（如果支持）
        if (protocolSupport.isWebTransport()) {
            chain.add(ChannelType.WEBSOCKET); // 暂时用WebSocket替代WebTransport
        }

        // 2. WebSocket（如果支持）
        if (protocolSupport.isWebSocket()) {
            chain.add(ChannelType.WEBSOCKET);
        }

        // 3. SSE（如果支持）
        if (protocolSupport.isSse()) {
            chain.add(ChannelType.SSE);
        }

        // 4. MQTT（如果支持）
        if (protocolSupport.isMqtt()) {
            chain.add(ChannelType.MQTT);
        }

        // 5. Long-Polling（总是支持）
        chain.add(ChannelType.LONG_POLLING);

        // 6. Polling（总是支持）
        chain.add(ChannelType.POLLING);

        log.debug("[SmartChannel] 严格降级链: {}", chain);
        return chain;
    }
}