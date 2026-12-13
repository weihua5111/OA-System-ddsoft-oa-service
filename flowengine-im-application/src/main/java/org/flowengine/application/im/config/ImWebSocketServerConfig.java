package org.flowengine.application.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.web.ImWebSocketHandler;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.flowengine.infrastructure.im.config.ImRequireTokenPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import jakarta.annotation.PostConstruct;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

/**
 * FlowEngine IM 原生 WebSocket 配置（非 STOMP）
 * <p>
 * 端点: /ws-im-native/websocket/{userId}
 * 鉴权: 强制 Sa-Token（Authorization / token）；userId 仅以 token 为准，path/query 只做一致性校验。
 *
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ImWebSocketServerConfig implements WebSocketConfigurer {

    private static final Set<String> RESERVED = Set.of(
            "websocket", "ws-im-native", "ws-im", "resource", "dev-api", "api", "fe", "im"
    );

    private final ImWebSocketHandler imWebSocketHandler;

    private final ConnectionTicketService connectionTicketService;

    /** 第二十波 im9：握手鉴权经领域端口，真源仍是 ImSaTokenBinder（infra 侧委托）。 */
    private final ImSecurityPort securityPort;

    /**
     * 仅保留给启动守卫与启动日志。
     *
     * <p>握手已改为「只认连接票据」，不再有免票分支，因此这个开关不再能放开鉴权；
     * 之所以仍读取，是为了让 {@link ImRequireTokenPolicy} 在prod 下继续拦住
     * 「有人以为关掉它就能免票调试」这种误配置。真正生效的开关是连接票据。</p>
     */
    @Value("${flowengine.im.websocket.require-token:true}")
    private boolean requireToken;

    /**
     * 允许的 Origin 模式。默认 {@code *} 允许任意域名（跨域由 Token 鉴权兜底）。
     * 如需限制可配逗号分隔列表，例如 {@code https://a.com,https://b.com}。
     */
    @Value("${flowengine.im.websocket.allowed-origin-patterns:*}")
    private String allowedOriginPatterns;

    @Value("${spring.profiles.active:}")
    private String activeProfiles;

    @PostConstruct
    void assertTokenPolicy() {
        ImRequireTokenPolicy.assertSafeOrWarn(requireToken, "WS", activeProfiles, log);
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        HandshakeInterceptor interceptor = new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(
                    ServerHttpRequest request,
                    ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Map<String, Object> attributes) {
                String claimed = resolveClaimedUserId(request);

                // 只认票据：URL 上只出现短时效票据，access token 不落进访问日志。
                // 换回的令牌写进会话属性供上行消息绑定登录态，全程不出服务端。
                //
                // 原先「票据优先、URL token 兜底」的写法已拆除：前端改造完毕后兜底分支
                // 永不命中，却让凭据继续走 URL。require-token=false 的调试分支保留 ——
                // 那由 ImRequireTokenPolicy 在 prod 下拦截，属另一套有意保留的机制。
                String ticket = firstQueryValue(request, ConnectionTicketService.PARAM);
                if (ticket == null || ticket.isBlank()) {
                    log.warn("[IM-WS] 握手拒绝：缺少连接票据, uri={}", request.getURI());
                    return false;
                }
                String granted = connectionTicketService.resolve(ticket, "im");
                String userId = granted == null ? null : securityPort.authenticate(granted, claimed);
                if (userId == null || userId.isBlank()) {
                    log.warn("[IM-WS] 握手拒绝：票据无效或已过期, uri={}", request.getURI());
                    return false;
                }
                attributes.put("userId", userId);
                attributes.put("token", granted);
                putDeviceAttrs(request, attributes);
                log.info("[IM-WS] 握手通过(票据): userId={}, deviceId={}", userId, attributes.get("deviceId"));
                return true;
            }

            @Override
            public void afterHandshake(
                    ServerHttpRequest request,
                    ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Exception exception) {
                // no-op
            }
        };

        String[] origins = allowedOriginPatterns == null || allowedOriginPatterns.isBlank()
                ? new String[]{"*"}
                : allowedOriginPatterns.split("\\s*,\\s*");

        registry.addHandler(imWebSocketHandler, "/ws-im-native/websocket")
                .addInterceptors(interceptor)
                .setAllowedOriginPatterns(origins);

        registry.addHandler(imWebSocketHandler, "/ws-im-native/websocket/{userId}")
                .addInterceptors(interceptor)
                .setAllowedOriginPatterns(origins);

        log.info("[IM-WS] 原生WebSocket端点已注册: /ws-im-native/websocket[/{{userId}}], require-token={}, origins={}",
                requireToken, String.join(",", origins));
    }

    private static String resolveClaimedUserId(ServerHttpRequest request) {
        String fromQuery = firstQueryValue(request, "userId");
        if (isValidUserId(fromQuery)) {
            return fromQuery.trim();
        }
        String path = request.getURI().getPath();
        if (path != null) {
            String[] parts = path.split("/");
            for (int i = parts.length - 1; i >= 0; i--) {
                if (isValidUserId(parts[i])) {
                    return parts[i].trim();
                }
            }
        }
        return null;
    }

    private static String firstQueryValue(ServerHttpRequest request, String... names) {
        String query = request.getURI().getRawQuery();
        if (query == null || query.isBlank()) {
            query = request.getURI().getQuery();
        }
        if (query == null || query.isBlank()) {
            return null;
        }
        for (String name : names) {
            for (String param : query.split("&")) {
                int eq = param.indexOf('=');
                if (eq <= 0) continue;
                String key = URLDecoder.decode(param.substring(0, eq), StandardCharsets.UTF_8);
                if (!name.equalsIgnoreCase(key)) continue;
                String value = URLDecoder.decode(param.substring(eq + 1), StandardCharsets.UTF_8);
                if (value != null && !value.isBlank()) {
                    return value.trim();
                }
            }
        }
        return null;
    }

    private static boolean isValidUserId(String part) {
        if (part == null || part.isBlank()) return false;
        String p = part.trim();
        return !RESERVED.contains(p.toLowerCase());
    }

    private static void putDeviceAttrs(ServerHttpRequest request, Map<String, Object> attributes) {
        String deviceId = firstQueryValue(request, "deviceId", "instanceId");
        if (deviceId == null || deviceId.isBlank()) {
            deviceId = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        String deviceType = firstQueryValue(request, "deviceType");
        if (deviceType == null || deviceType.isBlank()) {
            deviceType = "WEB";
        }
        attributes.put("deviceId", deviceId.trim());
        attributes.put("instanceId", deviceId.trim());
        attributes.put("deviceType", deviceType.trim().toUpperCase());
    }
}
