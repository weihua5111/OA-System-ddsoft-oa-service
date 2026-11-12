package org.flowengine.studio.api.collab;

import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.security.CorsOriginUtils;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.studio.application.StudioCollabApplicationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;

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
    private final ConnectionTicketService connectionTicketService;

    // 20261001-chenweihua：收窄免登录——默认关闭访客入口，握手必须携带有效 token；
    // 后续如需临时放开围观，可显式配置 flowengine.studio.collab.allow-guest=true
    @Value("${flowengine.studio.collab.allow-guest:false}")
    private boolean allowGuest;

    /**
     * 跨域来源白名单，与 HTTP 侧（CorsSecurityConfig / SecurityHeaderFilter / CryptoFilter）共用同一配置项。
     */
    @Value("${flowengine.cors.allowed-origins:}")
    private String allowedOriginsConfig;

    /** 解析后的白名单，启动时算一次，握手路径上不再切分字符串。 */
    private String[] allowedOriginPatterns = new String[0];

    /**
     * 20261001-chenweihua：协作端点原为 setAllowedOriginPatterns("*")，等价于忽略配置放行任意站点，
     * 与 HTTP 侧收紧后的白名单口径不一致（一处收紧、另一处放通）。
     * 这里改为同一白名单：白名单内来源放行，白名单为空时 Spring 只放行同源请求，
     * 跨域一律拒绝——与 HTTP 侧「留空即关闭全部跨域授权」的 fail-closed 口径对齐。
     */
    @jakarta.annotation.PostConstruct
    public void initAllowedOriginPatterns() {
        Set<String> origins = CorsOriginUtils.parse(allowedOriginsConfig);
        this.allowedOriginPatterns = origins.toArray(new String[0]);
        if (origins.isEmpty()) {
            log.warn("[安全告警] flowengine.cors.allowed-origins 为空，/studio/collab 只放行同源握手；"
                    + "需要跨域协作时必须显式枚举前端来源域名。");
        } else {
            log.info("[安全配置] /studio/collab 跨域白名单已启用：{}", origins);
        }
    }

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
                        String clientId = queryValue(query, "clientId");
                        String name = queryValue(query, "name");
                        if (projectId.isEmpty()) {
                            return false;
                        }
                        // 只认票据：access token 不该出现在 URL 里（会进浏览历史与访问日志），
                        // 握手只带短时效票据，服务端凭票换回令牌解析用户。
                        // 原先「票据优先、?token= 兜底」的写法已拆除：前端改造完毕后兜底分支
                        // 永不命中，却让凭据继续走 URL，安全改造等于落空。
                        String ticket = queryValue(query, ConnectionTicketService.PARAM);
                        if (ticket.isEmpty()) {
                            log.warn("[StudioCollab] 握手拒绝：缺少连接票据 project={}", projectId);
                            return false;
                        }
                        String granted = connectionTicketService.resolve(ticket, "studio");
                        if (granted == null) {
                            log.warn("[StudioCollab] 握手拒绝：票据无效或已过期 project={}", projectId);
                            return false;
                        }
                        String userId = userIdFromToken(granted);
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
                .setAllowedOriginPatterns(allowedOriginPatterns);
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
