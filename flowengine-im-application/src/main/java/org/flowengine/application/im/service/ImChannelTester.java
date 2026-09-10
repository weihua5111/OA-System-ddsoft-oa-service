package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 20260908-新增：IM通道测试服务
 * <p>
 * 20260911-修复：连通性改为读取本机会话注册表/配置；吞吐与成功率显式标注为 mock，
 * 避免运维把占位指标当真实压测结果。
 *
 * @author chenweihua, 2026-09-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImChannelTester {

    private final ImSmartChannelSelector smartChannelSelector;
    private final ImWebTransportService webTransportService;
    private final ImWebSocketSessionRegistry wsRegistry;
    private final ImSseService sseService;

    @Value("${flowengine.im.mqtt-enabled:false}")
    private boolean mqttEnabled;

    @Value("${flowengine.im.webtransport-enabled:false}")
    private boolean webTransportEnabled;

    /**
     * 通道测试结果
     */
    public static class ChannelTestResult {
        private String channelName;
        private boolean connected;
        private long latency;        // 延迟(ms)
        private Long throughput;      // 吞吐量(msg/s)，mock 时可为 null
        private Double successRate;   // 成功率，mock 时可为 null
        private String errorMessage;
        private long testTime;
        /** 吞吐/成功率是否为占位值（非实测） */
        private boolean mock;
        private Integer localOnlineCount;

        public String getChannelName() { return channelName; }
        public void setChannelName(String channelName) { this.channelName = channelName; }
        public boolean isConnected() { return connected; }
        public void setConnected(boolean connected) { this.connected = connected; }
        public long getLatency() { return latency; }
        public void setLatency(long latency) { this.latency = latency; }
        public Long getThroughput() { return throughput; }
        public void setThroughput(Long throughput) { this.throughput = throughput; }
        public Double getSuccessRate() { return successRate; }
        public void setSuccessRate(Double successRate) { this.successRate = successRate; }
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        public long getTestTime() { return testTime; }
        public void setTestTime(long testTime) { this.testTime = testTime; }
        public boolean isMock() { return mock; }
        public void setMock(boolean mock) { this.mock = mock; }
        public Integer getLocalOnlineCount() { return localOnlineCount; }
        public void setLocalOnlineCount(Integer localOnlineCount) { this.localOnlineCount = localOnlineCount; }
    }

    public Map<String, Object> testAllChannels() {
        log.info("[ChannelTester] 开始测试所有通道...");

        Map<String, Object> results = new HashMap<>();
        List<ChannelTestResult> channelResults = new ArrayList<>();

        channelResults.add(testWebSocket());
        channelResults.add(testSSE());
        channelResults.add(testMQTT());
        channelResults.add(testWebTransport());

        results.put("testResults", channelResults);
        results.put("summary", generateSummary(channelResults));
        results.put("recommendations", generateRecommendations(channelResults));
        results.put("testTime", System.currentTimeMillis());
        results.put("metricsAreMock", true);
        results.put("note", "throughput/successRate 为占位字段（mock=true），仅 localOnlineCount/connected 来自本机状态");

        log.info("[ChannelTester] 通道测试完成: connected WS={}, SSE={}",
                channelResults.get(0).isConnected(), channelResults.get(1).isConnected());
        return results;
    }

    private ChannelTestResult testWebSocket() {
        ChannelTestResult result = new ChannelTestResult();
        result.setChannelName("WebSocket");
        result.setTestTime(System.currentTimeMillis());
        result.setMock(true);

        try {
            long startTime = System.currentTimeMillis();
            int online = wsRegistry.onlineCount();
            result.setLocalOnlineCount(online);
            // 本机有会话注册表可用即视为通道就绪；connected=在线数>0 表示有活跃连接
            result.setConnected(online > 0);
            result.setLatency(System.currentTimeMillis() - startTime);
            result.setThroughput(null);
            result.setSuccessRate(null);
            if (online == 0) {
                result.setErrorMessage("本机当前无 WebSocket 在线会话（通道可用，尚未有客户端连接）");
            }
            log.info("[ChannelTester] WebSocket: online={}, latency={}ms", online, result.getLatency());
        } catch (Exception e) {
            result.setConnected(false);
            result.setErrorMessage(e.getMessage());
            log.error("[ChannelTester] WebSocket测试失败: {}", e.getMessage());
        }
        return result;
    }

    private ChannelTestResult testSSE() {
        ChannelTestResult result = new ChannelTestResult();
        result.setChannelName("SSE");
        result.setTestTime(System.currentTimeMillis());
        result.setMock(true);

        try {
            long startTime = System.currentTimeMillis();
            Map<String, Object> stats = sseService.getStats();
            Object onlineObj = stats != null ? stats.get("onlineUsers") : null;
            int online = onlineObj instanceof Number n ? n.intValue() : 0;
            result.setLocalOnlineCount(online);
            result.setConnected(online > 0);
            result.setLatency(System.currentTimeMillis() - startTime);
            result.setThroughput(null);
            result.setSuccessRate(null);
            if (online == 0) {
                result.setErrorMessage("本机当前无 SSE 在线连接（通道可用，尚未有客户端连接）");
            }
            log.info("[ChannelTester] SSE: online={}, latency={}ms", online, result.getLatency());
        } catch (Exception e) {
            result.setConnected(false);
            result.setErrorMessage(e.getMessage());
            log.error("[ChannelTester] SSE测试失败: {}", e.getMessage());
        }
        return result;
    }

    private ChannelTestResult testMQTT() {
        ChannelTestResult result = new ChannelTestResult();
        result.setChannelName("MQTT");
        result.setTestTime(System.currentTimeMillis());
        result.setMock(true);

        try {
            long startTime = System.currentTimeMillis();
            if (!mqttEnabled) {
                result.setConnected(false);
                result.setErrorMessage("MQTT未启用（flowengine.im.mqtt-enabled=false）");
                result.setLatency(System.currentTimeMillis() - startTime);
                return result;
            }
            result.setConnected(false);
            result.setLatency(System.currentTimeMillis() - startTime);
            result.setThroughput(null);
            result.setSuccessRate(null);
            result.setErrorMessage("MQTT 已配置启用，但本接口不做真实 Broker 握手探测");
            log.warn("[ChannelTester] MQTT 启用但未做真实连通探测");
        } catch (Exception e) {
            result.setConnected(false);
            result.setErrorMessage(e.getMessage());
            log.error("[ChannelTester] MQTT测试失败: {}", e.getMessage());
        }
        return result;
    }

    private ChannelTestResult testWebTransport() {
        ChannelTestResult result = new ChannelTestResult();
        result.setChannelName("WebTransport");
        result.setTestTime(System.currentTimeMillis());

        try {
            long start = System.currentTimeMillis();
            Map<String, Object> st = webTransportService.getStats();
            boolean ready = webTransportService.isRuntimeReady();
            result.setLatency(System.currentTimeMillis() - start);
            result.setMock(!ready);
            result.setConnected(ready);
            result.setThroughput(null);
            result.setSuccessRate(null);
            Object sessions = st.get("sessions");
            if (sessions instanceof Map<?, ?> m && m.get("activeConnections") instanceof Number n) {
                result.setLocalOnlineCount(n.intValue());
            } else {
                result.setLocalOnlineCount(0);
            }
            result.setErrorMessage(String.valueOf(st.getOrDefault("note", st.get("status"))));
        } catch (Exception e) {
            result.setConnected(false);
            result.setMock(true);
            result.setErrorMessage(e.getMessage());
            log.error("[ChannelTester] WebTransport测试失败: {}", e.getMessage());
        }
        return result;
    }

    private Map<String, Object> generateSummary(List<ChannelTestResult> results) {
        long totalChannels = results.size();
        long connectedChannels = results.stream().filter(ChannelTestResult::isConnected).count();
        double avgLatency = results.stream()
                .filter(ChannelTestResult::isConnected)
                .mapToLong(ChannelTestResult::getLatency)
                .average()
                .orElse(0.0);

        return Map.of(
                "totalChannels", totalChannels,
                "connectedChannels", connectedChannels,
                "connectionRate", (double) connectedChannels / totalChannels,
                "averageLatency", avgLatency,
                "status", connectedChannels > 0 ? "PARTIAL" : "IDLE",
                "metricsAreMock", true
        );
    }

    private List<String> generateRecommendations(List<ChannelTestResult> results) {
        List<String> recommendations = new ArrayList<>();

        boolean webSocketOk = results.stream()
                .anyMatch(r -> r.getChannelName().equals("WebSocket") && r.isConnected());
        boolean sseOk = results.stream()
                .anyMatch(r -> r.getChannelName().equals("SSE") && r.isConnected());
        boolean mqttOk = results.stream()
                .anyMatch(r -> r.getChannelName().equals("MQTT") && r.isConnected());

        if (webSocketOk) {
            recommendations.add("本机有 WebSocket 在线会话");
        } else {
            recommendations.add("本机暂无 WebSocket 在线会话（通道仍可用）");
        }

        if (sseOk) {
            recommendations.add("本机有 SSE 在线连接");
        } else {
            recommendations.add("本机暂无 SSE 在线连接（通道仍可用）");
        }

        if (!mqttOk) {
            recommendations.add("MQTT未启用或未探测成功；弱网/移动端场景需部署 EMQX 并做真实连通检查");
        }

        recommendations.add("throughput/successRate 为 mock；通道推荐为启发式评分，非 ML");

        return recommendations;
    }

    public Map<String, Object> getDiagnostics() {
        Map<String, Object> diagnostics = new HashMap<>();

        diagnostics.put("system", Map.of(
                "javaVersion", System.getProperty("java.version"),
                "osName", System.getProperty("os.name"),
                "osVersion", System.getProperty("os.version"),
                "availableProcessors", Runtime.getRuntime().availableProcessors(),
                "maxMemory", Runtime.getRuntime().maxMemory() / (1024 * 1024) + "MB"
        ));

        diagnostics.put("channelStats", smartChannelSelector.getChannelStats());
        diagnostics.put("webTransport", webTransportService.getStats());
        diagnostics.put("localOnline", Map.of(
                "websocket", wsRegistry.onlineCount(),
                "sse", sseService.getStats().getOrDefault("onlineUsers", 0)
        ));

        return diagnostics;
    }
}
