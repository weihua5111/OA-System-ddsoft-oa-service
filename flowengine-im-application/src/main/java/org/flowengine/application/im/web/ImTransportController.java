package org.flowengine.application.im.web;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImBrowserSupportDetector;
import org.flowengine.application.im.service.ImChannelTester;
import org.flowengine.application.im.service.ImMessageReliabilityService;
import org.flowengine.application.im.service.ImSmartChannelSelector;
import org.flowengine.application.im.service.ImWebTransportService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260908-新增：IM传输层管理控制器
 * <p>
 * 功能说明：
 * 1. 获取智能通道选择推荐
 * 2. 获取各通道性能统计
 * 3. WebTransport功能信息和状态
 * 4. 传输层健康检查
 * 5. 通道连通性测试
 *
 * @author chenweihua, 2026-09-08
 */
@Slf4j
@RestController
@RequestMapping("/fe/im/transport")
@RequiredArgsConstructor
public class ImTransportController {

    private final ImSmartChannelSelector smartChannelSelector;
    private final ImWebTransportService webTransportService;
    private final ImChannelTester channelTester;
    private final ImBrowserSupportDetector browserDetector;
    private final ImMessageReliabilityService reliabilityService;

    /**
     * 获取智能通道推荐
     *
     * @param userId 用户ID
     * @param userAgent 用户代理（可选）
     * @return 推荐通道列表
     */
    @GetMapping("/recommend")
    public Map<String, Object> getRecommendedChannels(
            @RequestParam String userId,
            @RequestParam(required = false) String userAgent) {

        List<Map<String, Object>> recommendations = 
                smartChannelSelector.getRecommendedChannels(userId, userAgent);

        return Map.of(
                "userId", userId,
                "userAgent", userAgent != null ? userAgent : "unknown",
                "recommendations", recommendations,
                "timestamp", System.currentTimeMillis()
        );
    }

    /**
     * 获取通道性能统计
     *
     * @return 各通道统计信息
     */
    @GetMapping("/stats")
    public Map<String, Object> getChannelStats() {
        return Map.of(
                "channelStats", smartChannelSelector.getChannelStats(),
                "timestamp", System.currentTimeMillis()
        );
    }

    /**
     * WebTransport功能信息
     *
     * @return WebTransport功能说明
     */
    @GetMapping("/webtransport/info")
    @ConditionalOnProperty(prefix = "flowengine.im", name = "webtransport-enabled", havingValue = "true")
    public Map<String, Object> getWebTransportInfo() {
        return webTransportService.getFeatureDescription();
    }

    /**
     * WebTransport统计信息
     *
     * @param userAgent 用户代理（可选）
     * @return WebTransport统计
     */
    @GetMapping("/webtransport/stats")
    @ConditionalOnProperty(prefix = "flowengine.im", name = "webtransport-enabled", havingValue = "true")
    public Map<String, Object> getWebTransportStats(@RequestParam(required = false) String userAgent) {
        return webTransportService.getStats(userAgent);
    }

    /**
     * 传输层健康检查
     *
     * @return 健康状态
     */
    @GetMapping("/health")
    public Map<String, Object> healthCheck() {
        // 检查各通道状态
        boolean webSocketHealthy = checkWebSocketHealth();
        boolean sseHealthy = checkSSEHealth();
        boolean mqttHealthy = checkMQTTHealth();
        boolean webTransportHealthy = webTransportService.isSupported();

        Map<String, Object> health = Map.of(
                "status", (webSocketHealthy || sseHealthy) ? "UP" : "DOWN",
                "components", Map.of(
                        "websocket", Map.of("status", webSocketHealthy ? "UP" : "DOWN"),
                        "sse", Map.of("status", sseHealthy ? "UP" : "DOWN"),
                        "mqtt", Map.of("status", mqttHealthy ? "UP" : "DOWN"),
                        "webtransport", Map.of("status", webTransportHealthy ? "UP" : "DOWN")
                ),
                "timestamp", System.currentTimeMillis()
        );

        log.info("[Transport] 健康检查: {}", health);
        return health;
    }

    /**
     * 测试所有通道连通性
     *
     * @return 测试结果
     */
    @GetMapping("/test")
    public Map<String, Object> testAllChannels() {
        log.info("[Transport] 开始通道连通性测试");
        return channelTester.testAllChannels();
    }

    /**
     * 获取诊断信息
     *
     * @return 诊断信息
     */
    @GetMapping("/diagnostics")
    public Map<String, Object> getDiagnostics() {
        return channelTester.getDiagnostics();
    }

    /**
     * 20260908-新增：检测浏览器协议支持情况
     *
     * @param userAgent 用户代理
     * @return 协议支持情况
     */
    @GetMapping("/browser-support")
    public Map<String, Object> detectBrowserSupport(@RequestParam String userAgent) {
        ImBrowserSupportDetector.ProtocolSupport support = 
                browserDetector.detectProtocolSupport(userAgent);
        
        ImBrowserSupportDetector.BrowserInfo browserInfo = 
                browserDetector.detectBrowser(userAgent);
        
        return Map.of(
                "userAgent", userAgent,
                "browserInfo", Map.of(
                        "type", browserInfo.getType().name(),
                        "version", browserInfo.getVersion(),
                        "os", browserInfo.getOs(),
                        "mobile", browserInfo.isMobile(),
                        "tablet", browserInfo.isTablet()
                ),
                "protocolSupport", Map.of(
                        "webSocket", support.isWebSocket(),
                        "sse", support.isSse(),
                        "mqtt", support.isMqtt(),
                        "webTransport", support.isWebTransport()
                ),
                "recommendedProtocol", support.getRecommendedProtocol(),
                "reason", support.getReason(),
                "timestamp", System.currentTimeMillis()
        );
    }

    /**
     * 20260908-新增：获取严格降级链
     *
     * @param userAgent 用户代理
     * @return 降级链
     */
    @GetMapping("/degradation-chain")
    public Map<String, Object> getDegradationChain(@RequestParam String userAgent) {
        List<ImSmartChannelSelector.ChannelType> chain = 
                smartChannelSelector.getStrictDegradationChain(userAgent);
        
        return Map.of(
                "userAgent", userAgent,
                "degradationChain", chain.stream()
                        .map(Enum::name)
                        .toList(),
                "chainLength", chain.size(),
                "timestamp", System.currentTimeMillis()
        );
    }

    /**
     * 20260908-新增：获取可靠性统计
     *
     * @return 可靠性统计信息
     */
    @GetMapping("/reliability/stats")
    public Map<String, Object> getReliabilityStats() {
        return reliabilityService.getReliabilityStats();
    }

    /**
     * 检查WebSocket健康状态
     */
    private boolean checkWebSocketHealth() {
        // 实际实现应该检查WebSocket连接数、错误率等
        // 这里返回true作为占位符
        return true;
    }

    /**
     * 检查SSE健康状态
     */
    private boolean checkSSEHealth() {
        // 实际实现应该检查SSE连接数、错误率等
        // 这里返回true作为占位符
        return true;
    }

    /**
     * 检查MQTT健康状态
     */
    private boolean checkMQTTHealth() {
        // 实际实现应该检查MQTT Broker连接状态
        // 这里返回false作为占位符（需要部署EMQX）
        return false;
    }
}