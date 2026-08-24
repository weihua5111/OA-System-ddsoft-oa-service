package org.flowengine.oaproject.task.config.ws;

import org.flowengine.oaproject.task.application.ws.CollabTaskWsHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 实时协同 WebSocket 配置（B-P3-04 / C6）
 *
 * <p>注册处理器到 /oa/task/ws。SockJS 不启用（前端用原生 WebSocket 直连）。
 * C6 安全收敛：
 * - 增加握手鉴权拦截器 {@link CollabTaskWsAuthInterceptor}，未登录拒绝建立连接；
 * - allowedOriginPatterns 由通配 "*" 收紧为可配置白名单，默认仅放行本地开发来源。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Configuration
@EnableWebSocket
public class CollabTaskWsConfig implements WebSocketConfigurer {

    public static final String WS_ENDPOINT = "/oa/task/ws";

    /** 允许的来源（逗号分隔）；生产部署请通过配置项覆盖为实际前端来源 */
    @Value("${collab.websocket.allowed-origins:http://localhost:5173,http://localhost:9527,http://127.0.0.1:5173,http://127.0.0.1:9527}")
    private String allowedOrigins;

    private final CollabTaskWsHandler collabTaskWsHandler;
    private final CollabTaskWsAuthInterceptor authInterceptor;

    public CollabTaskWsConfig(CollabTaskWsHandler collabTaskWsHandler,
                              CollabTaskWsAuthInterceptor authInterceptor) {
        this.collabTaskWsHandler = collabTaskWsHandler;
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(collabTaskWsHandler, WS_ENDPOINT)
                .addInterceptors(authInterceptor)
                .setAllowedOriginPatterns(Arrays.stream(allowedOrigins.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toList())
                        .toArray(new String[0]));
    }
}