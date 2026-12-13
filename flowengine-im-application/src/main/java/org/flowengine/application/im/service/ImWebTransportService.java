package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * WebTransport 门面。
 * <p>
 * <b>可以真用</b>——不是协议不行，而是需要：
 * <ol>
 *   <li>本机安装 webtransport4j（pre-1.0，Maven Central 尚无稳定版）；</li>
 *   <li>{@code webtransport-enabled=true} + PEM 证书；</li>
 *   <li>客户端 Chrome/Edge：{@code new WebTransport(https://host:port/path?userId=)}</li>
 * </ol>
 * 服务端由 ImWebTransportServerBootstrap（infrastructure）拉起独立 UDP/QUIC 端口（与 Tomcat WS 并行）。
 * 推送已接入 {@code ImRealtimePushService}（WT 优先于 WS/SSE）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImWebTransportService {

    private final ImBrowserSupportDetector browserDetector;
    private final org.flowengine.im.domain.repository.ImWebTransportRuntimePort bootstrap;
    private final org.flowengine.im.domain.repository.ImWebTransportSessionPort sessionRegistry;

    @Value("${flowengine.im.webtransport-enabled:false}")
    private boolean enabled;

    public enum ConnectionState {
        DISCONNECTED, CONNECTING, CONNECTED, CLOSING, ERROR, DISABLED, LIBRARY_MISSING, CERT_MISSING
    }

    public enum StreamType {
        UNIDIRECTIONAL, BIDIRECTIONAL, DATAGRAM
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** 真实 QUIC 监听是否在跑 */
    public boolean isRuntimeReady() {
        return bootstrap.isRuntimeReady();
    }

    public boolean isSupported(String userAgent) {
        if (!enabled) return false;
        if (userAgent == null || userAgent.isEmpty()) return bootstrap.isLibraryPresent();
        return browserDetector.detectProtocolSupport(userAgent).isWebTransport();
    }

    public boolean isSupported() {
        return enabled && bootstrap.isLibraryPresent();
    }

    /**
     * 服务端不主动「连接」客户端；保留 API 兼容，返回当前运行态。
     */
    public CompletableFuture<ConnectionState> connect(String userId, String serverUrl) {
        if (!enabled) {
            return CompletableFuture.completedFuture(ConnectionState.DISABLED);
        }
        // 第二十波 im9：原 switch(枚举) 改按同名字符串分支，分支集与原枚举常量一一对应，
        // default 兜底口径不变（DISABLED 或未来新增态一律落 DISABLED 语义）。
        return CompletableFuture.completedFuture(switch (bootstrap.getStatusName()) {
            case "RUNNING" -> ConnectionState.CONNECTED;
            case "LIBRARY_MISSING" -> ConnectionState.LIBRARY_MISSING;
            case "CERT_MISSING" -> ConnectionState.CERT_MISSING;
            case "STARTING" -> ConnectionState.CONNECTING;
            case "FAILED" -> ConnectionState.ERROR;
            default -> ConnectionState.DISABLED;
        });
    }

    public CompletableFuture<Boolean> sendData(String streamId, byte[] data, StreamType streamType) {
        // streamId 在本实现中映射为 userId（与注册表一致）
        if (streamId == null || data == null) {
            return CompletableFuture.completedFuture(false);
        }
        boolean ok = sessionRegistry.send(streamId, new String(data, java.nio.charset.StandardCharsets.UTF_8));
        return CompletableFuture.completedFuture(ok);
    }

    public CompletableFuture<byte[]> receiveData(String streamId) {
        return CompletableFuture.completedFuture(new byte[0]);
    }

    public void disconnect(String userId) {
        sessionRegistry.dropAllSessions(userId);
    }

    public Map<String, Object> getStats(String userAgent) {
        Map<String, Object> stats = new HashMap<>(bootstrap.getStats());
        stats.put("browserSupported", isSupported(userAgent));
        stats.put("implemented", bootstrap.isLibraryPresent());
        stats.put("mock", !bootstrap.isRuntimeReady());
        stats.put("priorityInPush", "WebTransport > WebSocket > SSE > Polling");
        if (!enabled) {
            stats.put("note", "开关关闭。打开后需 webtransport4j + PEM，详见 docs/20260911-WebTransport真实落地说明.md");
        } else if (!bootstrap.isLibraryPresent()) {
            stats.put("note", "库未安装：git clone webtransport4j && mvn install，再启用 Maven profile webtransport");
        } else if (!bootstrap.isRuntimeReady()) {
            stats.put("note", "库已在 classpath 但未 RUNNING：检查证书路径与 UDP 端口");
        } else {
            stats.put("note", "真实 HTTP/3 WebTransport 已运行，推送优先走本通道");
        }
        return stats;
    }

    public Map<String, Object> getStats() {
        return getStats(null);
    }

    public Map<String, Object> getFeatureDescription() {
        return Map.of(
                "name", "WebTransport",
                "enabled", enabled,
                "runtimeReady", bootstrap.isRuntimeReady(),
                "libraryPresent", bootstrap.isLibraryPresent(),
                "description", "基于 HTTP/3/QUIC 的实时通道；可与 WS 并行，推送优先 WT",
                "serverReady", bootstrap.isRuntimeReady(),
                "clientReady", true,
                "status", bootstrap.getStatusName(),
                "whyBest", List.of(
                        "多路复用，无 TCP 队头阻塞",
                        "可靠流 + 不可靠数据报",
                        "连接迁移（弱网/切换网络）",
                        "TLS1.3 内建于 QUIC"
                ),
                "ops", List.of(
                        "独立 UDP 端口（默认 4433）",
                        "需要有效 TLS 证书（浏览器要求）",
                        "网关需放行 UDP",
                        "webtransport4j 目前 pre-1.0"
                )
        );
    }
}
