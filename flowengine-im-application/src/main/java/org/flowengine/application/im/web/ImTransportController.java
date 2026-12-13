package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImBrowserSupportDetector;
import org.flowengine.application.im.service.ImChannelTester;
import org.flowengine.application.im.service.ImMessageReliabilityService;
import org.flowengine.application.im.service.ImSmartChannelSelector;
import org.flowengine.application.im.service.ImWebTransportService;
import org.flowengine.common.core.domain.R;
import org.flowengine.im.domain.repository.ImClusterPushPort;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.im.domain.repository.ImTransportPort;
import org.flowengine.im.domain.repository.ImWebSocketSessionPort;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * IM传输层管理控制器
 * <p>
 * 全部接口要求登录；健康检查改为本机真实状态，不再恒 true。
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
    private final ImWebSocketSessionPort wsRegistry;
    /**
     * 红线保留（第二十波 im9 复核，前提未变）：SSE 运行时装配必需类。
     * {@code GET /fe/im/transport/sse} 必须把 Spring 的 {@code SseEmitter} 直接回写给响应，
     * {@code createConnection} 按 §2.6 框架类型不得上端口；端口 {@code ImSsePort} 已覆盖
     * 统计/在线判据等纯 JDK 方法，本类只因 createConnection 依赖实现类。
     */
    private final ImSseService sseService;
    private final ImClusterPushPort clusterPushBridge;
    private final ImTransportPort transportService;
    private final ImSecurityPort securityUtil;
    /** 握手票据服务：SSE 建连只能靠 ?ticket= 鉴权（EventSource 发不出自定义请求头） */
    private final ConnectionTicketService connectionTicketService;

    @Value("${flowengine.im.mqtt-enabled:false}")
    private boolean mqttEnabled;

    @Value("${flowengine.im.webtransport-enabled:false}")
    private boolean webTransportEnabled;

    @GetMapping("/recommend")
    public R<Map<String, Object>> getRecommendedChannels(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String userAgent) {

        String uid = requireLoginUserId();
        // 禁止查询他人通道推荐
        if (userId != null && !userId.isBlank() && !uid.equals(userId)) {
            log.warn("[Transport] 拒绝查询他人通道推荐: login={}, claimed={}", uid, userId);
        }

        List<Map<String, Object>> recommendations =
                smartChannelSelector.getRecommendedChannels(uid, userAgent);

        return R.ok(Map.of(
                "userId", uid,
                "userAgent", userAgent != null ? userAgent : "unknown",
                "recommendations", recommendations,
                "timestamp", System.currentTimeMillis()
        ));
    }

    @GetMapping("/stats")
    public R<Map<String, Object>> getChannelStats() {
        return R.ok(Map.of(
                "channelStats", smartChannelSelector.getChannelStats(),
                "websocket", wsRegistry.getStats(),
                "sse", sseService.getStats(),
                "cluster", clusterPushBridge.getStats(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    @GetMapping("/webtransport/info")
    @ConditionalOnProperty(prefix = "flowengine.im", name = "webtransport-enabled", havingValue = "true")
    public R<Map<String, Object>> getWebTransportInfo() {
        return R.ok(webTransportService.getFeatureDescription());
    }

    @GetMapping("/webtransport/stats")
    @ConditionalOnProperty(prefix = "flowengine.im", name = "webtransport-enabled", havingValue = "true")
    public R<Map<String, Object>> getWebTransportStats(@RequestParam(required = false) String userAgent) {
        return R.ok(webTransportService.getStats(userAgent));
    }

    @GetMapping("/health")
    public R<Map<String, Object>> healthCheck() {
        // ws/sse 组件可用性改读本机真实状态。
        // 原因：原先 wsComponentUp/sseComponentUp 是硬编码 true，无论组件内部状态如何都报 UP，
        //      /fe/im/transport/health 的结论完全失真，运维没法据此判断通道能不能收发。
        // 口径与 ImChannelTester(20260911) 一致：会话注册表/统计读得到 = 通道就绪；
        // 「当前有没有客户端连着」用 hasActiveConnections 单独表达——
        // 在线数 0 只说明此刻没人连，不代表通道故障，不能拿它当健康结论。
        Map<String, Object> wsStats = safeStats(() -> wsRegistry.getStats());
        Map<String, Object> sseStats = safeStats(() -> sseService.getStats());
        boolean wsComponentUp = wsStats != null;
        boolean sseComponentUp = sseStats != null;
        // activeConnections 就是 wsRegistry.onlineCount() 的同一个计数，sse 侧沿用 onlineUsers，取值口径与改前一致
        int wsOnline = statInt(wsStats, "activeConnections");
        int sseOnline = statInt(sseStats, "onlineUsers");
        boolean mqttUp = mqttEnabled;
        // Health：报告真实运行态（RUNNING / LIBRARY_MISSING / DISABLED…）
        String wtStatus = webTransportService.getStats().getOrDefault("status", "DISABLED").toString();
        boolean wtReady = webTransportService.isRuntimeReady();
        Map<String, Object> websocket = new HashMap<>();
        websocket.put("status", wsComponentUp ? "UP" : "DOWN");
        websocket.put("localOnline", wsOnline);
        websocket.put("hasActiveConnections", wsOnline > 0);
        websocket.put("scope", "local");
        if (!wsComponentUp) {
            websocket.put("error", "WebSocket 会话注册表状态读取失败");
        }

        Map<String, Object> sse = new HashMap<>();
        sse.put("status", sseComponentUp ? "UP" : "DOWN");
        sse.put("localOnline", sseOnline);
        sse.put("hasActiveConnections", sseOnline > 0);
        sse.put("scope", "local");
        if (!sseComponentUp) {
            sse.put("error", "SSE 服务状态读取失败");
        }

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

        log.debug("[Transport] 健康检查: wsOnline={}, sseOnline={}, wsUp={}, sseUp={}",
                wsOnline, sseOnline, wsComponentUp, sseComponentUp);
        return R.ok(health);
    }

    /**
     * 读取通道组件的本机统计，读取异常视为「组件不可用」返回 null。
     *
     * <p>：健康检查自身不能因为组件内部状态异常（动态配置、发送线程池、Redis 等）
     * 抛异常，否则探测接口自己先挂掉、拿不到任何结论；这里把异常收敛成 DOWN。</p>
     *
     */
    private Map<String, Object> safeStats(Supplier<Map<String, Object>> statsSupplier) {
        try {
            return statsSupplier.get();
        } catch (Exception e) {
            log.warn("[Transport] 通道组件状态读取失败，判定为 DOWN: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 从统计里取整数值：缺失或非数字一律按 0 计，避免脏数据把探测接口整个带崩。
     *
     */
    private int statInt(Map<String, Object> stats, String key) {
        if (stats == null) {
            return 0;
        }
        Object value = stats.get(key);
        return value instanceof Number n ? n.intValue() : 0;
    }

    @GetMapping("/test")
    public R<Map<String, Object>> testAllChannels() {
        log.info("[Transport] 开始通道连通性测试");
        return R.ok(channelTester.testAllChannels());
    }

    @GetMapping("/diagnostics")
    public R<Map<String, Object>> getDiagnostics() {
        return R.ok(channelTester.getDiagnostics());
    }

    @GetMapping("/browser-support")
    public R<Map<String, Object>> detectBrowserSupport(@RequestParam String userAgent) {
        ImBrowserSupportDetector.ProtocolSupport support =
                browserDetector.detectProtocolSupport(userAgent);

        ImBrowserSupportDetector.BrowserInfo browserInfo =
                browserDetector.detectBrowser(userAgent);

        return R.ok(Map.of(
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
        ));
    }

    @GetMapping("/degradation-chain")
    public R<Map<String, Object>> getDegradationChain(@RequestParam String userAgent) {
        List<ImSmartChannelSelector.ChannelType> chain =
                smartChannelSelector.getStrictDegradationChain(userAgent);

        return R.ok(Map.of(
                "userAgent", userAgent,
                "degradationChain", chain.stream()
                        .map(Enum::name)
                        .toList(),
                "chainLength", chain.size(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    @GetMapping("/reliability/stats")
    public R<Map<String, Object>> getReliabilityStats() {
        return R.ok(reliabilityService.getReliabilityStats());
    }

    /**
     * 短轮询拉取（仅当前登录用户队列）。
     * 返回消息数组，与前端 {@code data.forEach} 约定一致。
     *
     * <p>20261007：本端点<b>刻意保持裸数组</b>，不套 {@code R}。前端轮询走的是原生
     * {@code fetch}（见 im-transport-poll.ts），不经 axios 包装，且直接用
     * {@code Array.isArray(data)} 判定响应——一旦套上统一外壳，数组判定恒为 false，
     * 消息拉取会静默失效。同模块的 sseConnect 同理（SSE 流，不能是 JSON 外壳）。</p>
     */
    @GetMapping("/poll")
    public List<Map<String, Object>> poll(@RequestParam(required = false) String lastMessageId) {
        String uid = requireLoginUserId();
        return transportService.poll(uid, lastMessageId);
    }

    /**
     * 长轮询（最多约 30s，仅当前登录用户队列）。
     * 返回消息数组，与前端约定一致。
     */
    @GetMapping("/long-poll")
    public List<Map<String, Object>> longPoll(@RequestParam(required = false) String lastMessageId) {
        String uid = requireLoginUserId();
        return transportService.longPoll(uid, lastMessageId);
    }

    /**
     * IM 专属 SSE 建连（前端降级链 websocket → sse → long-polling → polling 的第二级）
     *
     * <p>此前本控制器没有 SSE 映射，前端 {@code /fe/im/transport/sse/connect} 直接 404；
     * 而 {@link ImSseService#createConnection} 又全仓无调用方，导致 IM 的 SSE 通道
     * 建连侧一直是死的（推送侧却到处在用，于是 isUserOnline 恒为 false）。</p>
     *
     * <p>鉴权只认 {@code ?ticket=}：EventSource 无法携带自定义请求头，早期把 access token
     * 拼在 URL 上的写法会让长期凭据落进浏览历史、Referer 与网关日志。票据是一次性的短时效凭据，
     * 服务端凭它换回令牌，令牌不出现在 URL 上，也不回传给客户端。</p>
     *
     * <p>userId 一律以票据换回的令牌解析结果为准，<b>不接受客户端自报</b>，杜绝冒充。</p>
     *
     * @return 200 + text/event-stream 建立长连；票据无效返回 401，让 EventSource 触发
     *         onerror 走下一级降级（不能返回 200 + 错误事件：EventSource 会先触发 onopen，
     *         前端会误判为"已连上"而停在一个死通道上）
     */
    @SaIgnore
    @GetMapping(value = "/sse/connect", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> sseConnect(HttpServletRequest request) {
        String ticket = request.getParameter(ConnectionTicketService.PARAM);
        String token = connectionTicketService.resolve(ticket, "im");
        if (token == null) {
            log.warn("[Transport] SSE 连接被拒绝: 缺少有效连接票据");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        // 透传同 Tab 实例ID（与 WS 握手同源），服务端据此挤掉
        // 本 Tab 刷新/断线遗留的僵尸连接，避免其占满单用户上限后新连接被误拒 429
        String instanceId = request.getParameter("instanceId");
        try {
            return ResponseEntity.ok(sseService.createConnection(null, token, instanceId));
        } catch (IllegalArgumentException e) {
            // 票据换回的令牌已失效 / 会话过期
            log.warn("[Transport] SSE 连接被拒绝: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        } catch (IllegalStateException e) {
            // 单用户连接数已达上限
            log.warn("[Transport] SSE 连接被拒绝: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
    }

    /**
     * 取当前登录用户 ID，取不到即视为未登录。
     *
     * <p>：原先抛 {@code IllegalStateException}，它虽然也是 RuntimeException，
     * 但会被 {@code ApplicationGlobalExceptionHandler#handleRuntimeException} 兜底成
     * <b>500</b>（该方法带 {@code @ResponseStatus(INTERNAL_SERVER_ERROR)}）。结果就是：
     * 前端 IM 轮询在 token 缺失/过期时收到 500，而前端的致命状态判定只认 401/403/404
     * （见 im-transport-poll.ts#isFatalTransportHttpStatus），500 不是致命错误 →
     * 继续重试、日志刷 ERROR，问题现场反而更难定位。</p>
     *
     * <p>改成抛 {@code NotLoginException}：由专门的 handler 映射成 <b>401</b>，
     * 前端据此立即停止轮询并断连，符合「未登录就该是 401」的语义。</p>
     */
    private String requireLoginUserId() {
        String uid = securityUtil.getCurrentUserIdString();
        if (uid == null || uid.isBlank()) {
            throw new NotLoginException("未登录", StpUtil.getLoginType(), NotLoginException.NOT_TOKEN);
        }
        return uid;
    }
}
