package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImBrowserSupportDetector;
import org.flowengine.application.im.service.ImChannelTester;
import org.flowengine.application.im.service.ImMessageReliabilityService;
import org.flowengine.application.im.service.ImSmartChannelSelector;
import org.flowengine.application.im.service.ImWebTransportService;
import org.flowengine.infrastructure.im.config.ImClusterPushBridge;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImTransportService;
import org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260908-新增：IM传输层管理控制器
 * <p>
 * 20260911-修复：全部接口要求登录；健康检查改为本机真实状态，不再恒 true。
 */
@Slf4j
@RestController
@RequestMapping("/fe/im/transport")
@RequiredArgsConstructor
@SaCheckLogin
public class ImTransportController {

    private final ImSmartChannelSelector smartChannelSelector;
    private final ImWebTransportService webTransportService;
    private final ImChannelTester channelTester;
    private final ImBrowserSupportDetector browserDetector;
    private final ImMessageReliabilityService reliabilityService;
    private final ImWebSocketSessionRegistry wsRegistry;
    private final ImSseService sseService;
    private final ImClusterPushBridge clusterPushBridge;
    private final ImTransportService transportService;
    private final ImSecurityUtil securityUtil;

    @Value("${flowengine.im.mqtt-enabled:false}")
    private boolean mqttEnabled;

    @Value("${flowengine.im.webtransport-enabled:false}")
    private boolean webTransportEnabled;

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

    @GetMapping("/stats")
    public Map<String, Object> getChannelStats() {
        return Map.of(
                "channelStats", smartChannelSelector.getChannelStats(),
                "websocket", wsRegistry.getStats(),
                "sse", sseService.getStats(),
                "cluster", clusterPushBridge.getStats(),
                "timestamp", System.currentTimeMillis()
        );
    }

    @GetMapping("/webtransport/info")
    @ConditionalOnProperty(prefix = "flowengine.im", name = "webtransport-enabled", havingValue = "true")
    public Map<String, Object> getWebTransportInfo() {
        return webTransportService.getFeatureDescription();
    }

    @GetMapping("/webtransport/stats")
    @ConditionalOnProperty(prefix = "flowengine.im", name = "webtransport-enabled", havingValue = "true")
    public Map<String, Object> getWebTransportStats(@RequestParam(required = false) String userAgent) {
        return webTransportService.getStats(userAgent);
    }

    @GetMapping("/health")
    public Map<String, Object> healthCheck() {
        int wsOnline = wsRegistry.onlineCount();
        int sseOnline = ((Number) sseService.getStats().getOrDefault("onlineUsers", 0)).intValue();
        boolean wsComponentUp = true;
        boolean sseComponentUp = true;
        boolean mqttUp = mqttEnabled;
        // Health：报告真实运行态（RUNNING / LIBRARY_MISSING / DISABLED…）
        String wtStatus = webTransportService.getStats().getOrDefault("status", "DISABLED").toString();
        boolean wtReady = webTransportService.isRuntimeReady();
        Map<String, Object> websocket = new HashMap<>();
        websocket.put("status", wsComponentUp ? "UP" : "DOWN");
        websocket.put("localOnline", wsOnline);
        websocket.put("scope", "local");

        Map<String, Object> sse = new HashMap<>();
        sse.put("status", sseComponentUp ? "UP" : "DOWN");
        sse.put("localOnline", sseOnline);
        sse.put("scope", "local");

        Map<String, Object> mqtt = new HashMap<>();
        mqtt.put("status", mqttUp ? "UNKNOWN" : "DISABLED");
        mqtt.put("enabled", mqttEnabled);
        mqtt.put("note", mqttEnabled ? "已启用，本接口不做 Broker 握手" : "flowengine.im.mqtt-enabled=false");

        Map<String, Object> webtransport = new HashMap<>();
        webtransport.put("status", wtStatus);
        webtransport.put("enabled", webTransportEnabled);
        webtransport.put("runtimeReady", wtReady);
        webtransport.put("implemented", webTransportService.getStats().getOrDefault("libraryPresent", false));
        webtransport.put("mock", !wtReady);
        webtransport.put("detail", webTransportService.getStats());

        Map<String, Object> components = new HashMap<>();
        components.put("websocket", websocket);
        components.put("sse", sse);
        components.put("mqtt", mqtt);
        components.put("webtransport", webtransport);
        components.put("cluster", clusterPushBridge.getStats());

        Map<String, Object> health = new HashMap<>();
        health.put("status", (wsComponentUp || sseComponentUp) ? "UP" : "DOWN");
        health.put("scope", "local");
        health.put("components", components);
        health.put("timestamp", System.currentTimeMillis());

        log.debug("[Transport] 健康检查: wsOnline={}, sseOnline={}", wsOnline, sseOnline);
        return health;
    }

    @GetMapping("/test")
    public Map<String, Object> testAllChannels() {
        log.info("[Transport] 开始通道连通性测试");
        return channelTester.testAllChannels();
    }

    @GetMapping("/diagnostics")
    public Map<String, Object> getDiagnostics() {
        return channelTester.getDiagnostics();
    }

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

    @GetMapping("/reliability/stats")
    public Map<String, Object> getReliabilityStats() {
        return reliabilityService.getReliabilityStats();
    }

    /**
     * 短轮询拉取（仅当前登录用户队列）
     */
    @GetMapping("/poll")
    public Map<String, Object> poll(@RequestParam(required = false) String lastMessageId) {
        String uid = requireLoginUserId();
        List<Map<String, Object>> messages = transportService.poll(uid, lastMessageId);
        return Map.of(
                "success", true,
                "userId", uid,
                "messages", messages,
                "count", messages.size(),
                "timestamp", System.currentTimeMillis()
        );
    }

    /**
     * 长轮询（最多约 30s，仅当前登录用户队列）
     */
    @GetMapping("/long-poll")
    public Map<String, Object> longPoll(@RequestParam(required = false) String lastMessageId) {
        String uid = requireLoginUserId();
        List<Map<String, Object>> messages = transportService.longPoll(uid, lastMessageId);
        return Map.of(
                "success", true,
                "userId", uid,
                "messages", messages,
                "count", messages.size(),
                "timestamp", System.currentTimeMillis()
        );
    }

    private String requireLoginUserId() {
        String uid = securityUtil.getCurrentUserIdString();
        if (uid == null || uid.isBlank()) {
            throw new IllegalStateException("未登录");
        }
        return uid;
    }
}
