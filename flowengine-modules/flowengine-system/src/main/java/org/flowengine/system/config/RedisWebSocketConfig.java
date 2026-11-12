package org.flowengine.system.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.websocket.constant.WebSocketConstants;
import org.flowengine.system.controller.monitor.RedisWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistration;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Redis WebSocket CLI 配置
 * <p>
 * 注册 /ws-redis/cli 端点，提供 Redis 命令交互终端
 *
 * @author 陈伟华
 */
@Configuration
@EnableWebSocket
// 20261016-chenweihua-安全加固：该端点是「可直接执行 Redis 命令」的特权终端，
// 原实现未加任何开关，等价于默认全环境开启。现改为默认不注册，必须显式配置
// flowengine.redis-console.enabled=true 才会装配，避免测试/预发环境忘记关闭。
@ConditionalOnProperty(prefix = "flowengine.redis-console", name = "enabled", havingValue = "true", matchIfMissing = false)
@RequiredArgsConstructor
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RedisWebSocketConfig implements WebSocketConfigurer {

    private final RedisWebSocketHandler redisWebSocketHandler;

    /**
     * 20261016-chenweihua-安全加固：握手鉴权改为「连接票据」模式，注入票据服务。
     * 浏览器 WebSocket 发不出 Authorization 头，项目 sa-token 又是 is-read-cookie=false，
     * 在握手线程里直接调 StpUtil.checkLogin() 永远取不到令牌；若退而把长期令牌拼到 URL 上，
     * 又会把它写进浏览历史与代理访问日志。故与 common-websocket 的 PlusWebSocketInterceptor
     * 保持同一范式：前端先用 POST /auth/connection-ticket 换 60 秒短票据，URL 只带 ticket。
     */
    private final ConnectionTicketService connectionTicketService;

    /**
     * 20261016-chenweihua：允许的跨域来源，逗号分隔；留空 = 仅同源（Spring 默认行为）。
     * 显式拒绝 "*"：那等价于任意站点都可向本端点发起握手。
     */
    @Value("${flowengine.redis-console.allowed-origins:}")
    private String allowedOrigins;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        WebSocketHandlerRegistration registration = registry.addHandler(redisWebSocketHandler, "/ws-redis/cli");

        registration.addInterceptors(new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(
                    org.springframework.http.server.ServerHttpRequest request,
                    org.springframework.http.server.ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Map<String, Object> attributes) {
                // 20261016-chenweihua-安全加固：握手阶段即完成鉴权。
                // 原实现 beforeHandshake 只打 debug 日志后直接 return true，
                // 认证被推迟到 afterConnectionEstablished（连接建立后才 close），
                // 且依赖 WebSocket 线程内 Sa-Token 上下文可用——能否真正取到 token
                // 取决于容器实现，静态审查无法确认，属「假防线」。
                // 现在按项目既有票据范式握手即校验：票据 → 登录人 → 管理员角色，
                // 任一不满足直接拒绝握手（fail-closed）。
                try {
                    String ticket = ServletUtils.getParameter(ConnectionTicketService.PARAM);
                    String tokenValue = connectionTicketService.resolve(ticket, "redis");
                    if (tokenValue == null) {
                        log.warn("[Redis-WS] 握手被拒绝：缺少有效连接票据");
                        return false;
                    }
                    LoginUser loginUser = LoginHelper.getLoginUser(tokenValue);
                    if (loginUser == null) {
                        // 票据有效但会话已失效（被踢/被吊销），同样拒绝
                        log.warn("[Redis-WS] 握手被拒绝：票据对应的登录态已失效");
                        return false;
                    }
                    Set<String> roleKeys = loginUser.getRolePermission();
                    if (roleKeys == null
                            || RedisWebSocketHandler.ALLOWED_ROLE_KEYS.stream().noneMatch(roleKeys::contains)) {
                        log.warn("[Redis-WS] 握手被拒绝：非管理员用户 userId={}", loginUser.getUserId());
                        return false;
                    }
                    // 登录人随会话属性下沉给 handler：WebSocket 线程内没有 Sa-Token 上下文，
                    // handler 不能再依赖 StpUtil 取登录态（见 RedisWebSocketHandler 注释）。
                    attributes.put(WebSocketConstants.LOGIN_USER_KEY, loginUser);
                    // 20261017-chenweihua-安全加固（A01-7 遗留项）：握手令牌同样下沉，
                    // 供 handler 每条命令前复验登录态/吊销状态（revalidateSession）。
                    // 与 IM 模块同一范式（ImWebSocketServerConfig 的 attributes.put("token", granted)），
                    // 令牌只存服务端会话属性，绝不下发客户端。
                    attributes.put(RedisWebSocketHandler.TOKEN_ATTR_KEY, tokenValue);
                    log.info("[Redis-WS] 管理员握手通过: userId={}", loginUser.getUserId());
                    return true;
                } catch (Exception e) {
                    // 未登录 / 票据缺失 / 上下文异常统一按「拒绝握手」处理，
                    // 不把异常细节回给客户端
                    log.warn("[Redis-WS] WebSocket 握手鉴权失败: {}", e.getMessage());
                    return false;
                }
            }

            @Override
            public void afterHandshake(
                    org.springframework.http.server.ServerHttpRequest request,
                    org.springframework.http.server.ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Exception exception) {
                log.debug("[Redis-WS] WebSocket 握手完成");
            }
        });

        // 20261016-chenweihua-安全加固：原实现 setAllowedOriginPatterns("*")，
        // 任意站点均可向本端点发起握手（跨站 WebSocket 劫持面）。
        // 未配置白名单时不调用该方法，保持 Spring 默认的同源校验。
        String[] origins = parseAllowedOrigins();
        if (origins.length > 0) {
            registration.setAllowedOriginPatterns(origins);
        }

        log.info("[Redis-WS] Redis WebSocket CLI 端点已注册: /ws-redis/cli（需 flowengine.redis-console.enabled=true 才会装配）");
    }

    /**
     * 解析允许的跨域来源；返回空数组表示不放开任何跨域来源。
     */
    private String[] parseAllowedOrigins() {
        if (allowedOrigins == null || allowedOrigins.trim().isEmpty()) {
            return new String[0];
        }
        List<String> result = new ArrayList<>();
        for (String origin : allowedOrigins.split(",")) {
            String trimmed = origin.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if ("*".equals(trimmed)) {
                log.warn("[Redis-WS] 已忽略 flowengine.redis-console.allowed-origins 中的 \"*\"（不允许放开任意来源）");
                continue;
            }
            result.add(trimmed);
        }
        return result.toArray(new String[0]);
    }
}
