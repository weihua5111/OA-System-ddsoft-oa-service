package org.flowengine.studio.api.collab;

import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.StudioCollabApplicationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * Studio 协作端点。不复用 /resource/websocket。
 * 有 token 时以登录用户为准；无 token 且 allow-guest 时用 clientId（编辑器当前免登录）。
 * 20260920-chenweihua
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class StudioCollabWebSocketConfig implements WebSocketConfigurer {

    private final StudioCollabWebSocketHandler handler;
    private final StudioCollabApplicationService collabService;

    @Value("${flowengine.studio.collab.allow-guest:true}")
    private boolean allowGuest;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/studio/collab")
                .addInterceptors(new org.springframework.web.socket.server.HandshakeInterceptor() {
                    @Override
                    public boolean beforeHandshake(
                            org.springframework.http.server.ServerHttpRequest request,
                            org.springframework.http.server.ServerHttpResponse response,
                            org.springframework.web.socket.WebSocketHandler wsHandler,
                            java.util.Map<String, Object> attributes) {
                        String query = request.getURI().getRawQuery();
                        String projectId = queryValue(query, "projectId");
                        String token = queryValue(query, "token");
                        String clientId = queryValue(query, "clientId");
                        String name = queryValue(query, "name");
                        if (projectId.isEmpty()) {
                            return false;
                        }
                        String userId = userIdFromToken(token);
                        if (userId == null) {
                            if (!allowGuest || clientId.isEmpty()) {
                                log.warn("[StudioCollab] 握手拒绝 project={}", projectId);
                                return false;
                            }
                            userId = "guest:" + clientId;
                            if (name.isEmpty()) {
                                name = "访客";
                            }
                        }
                        String shareRole = collabService.resolveShareRole(projectId, queryValue(query, "share"));
                        attributes.put("shareRole", shareRole == null ? "" : shareRole);
                        attributes.put("projectId", projectId);
                        attributes.put("userId", userId);
                        attributes.put("name", name.isEmpty() ? userId : name);
                        // 断线补发起点；非法值当空，走整份快照。20260920-chenweihua
                        attributes.put("sinceSeq", queryValue(query, "sinceSeq"));
                        return true;
                    }

                    @Override
                    public void afterHandshake(
                            org.springframework.http.server.ServerHttpRequest request,
                            org.springframework.http.server.ServerHttpResponse response,
                            org.springframework.web.socket.WebSocketHandler wsHandler,
                            Exception exception) {
                    }
                })
                .setAllowedOriginPatterns("*");
    }

    private static String userIdFromToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            Object loginId = StpUtil.getLoginIdByToken(token);
            if (loginId == null) {
                return null;
            }
            String raw = String.valueOf(loginId);
            int idx = raw.lastIndexOf(':');
            return idx >= 0 && idx < raw.length() - 1 ? raw.substring(idx + 1) : raw;
        } catch (Exception error) {
            return null;
        }
    }

    private static String queryValue(String query, String key) {
        if (query == null || query.isEmpty()) {
            return "";
        }
        for (String part : query.split("&")) {
            int eq = part.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            if (!key.equals(part.substring(0, eq))) {
                continue;
            }
            return URLDecoder.decode(part.substring(eq + 1), StandardCharsets.UTF_8);
        }
        return "";
    }
}
