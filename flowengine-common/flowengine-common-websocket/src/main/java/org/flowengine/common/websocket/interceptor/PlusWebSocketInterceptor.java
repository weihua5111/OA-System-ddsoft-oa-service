package org.flowengine.common.websocket.interceptor;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.websocket.config.properties.WebSocketProperties;
import org.flowengine.common.websocket.limiter.WebSocketConnectionLimiter;
import org.flowengine.common.websocket.monitor.WebSocketMonitor;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;
import java.util.UUID;

import static org.flowengine.common.websocket.constant.WebSocketConstants.INSTANCE_ID_KEY;
import static org.flowengine.common.websocket.constant.WebSocketConstants.LOGIN_USER_KEY;

/**
 * WebSocket握手请求的拦截器
 *
 */
@Slf4j
@RequiredArgsConstructor
public class PlusWebSocketInterceptor implements HandshakeInterceptor {

    private final WebSocketProperties webSocketProperties;

    private final ConnectionTicketService connectionTicketService;

    /**
     * WebSocket握手之前执行的前置处理方法
     *
     * @param request    WebSocket握手请求
     * @param response   WebSocket握手响应
     * @param wsHandler  WebSocket处理程序
     * @param attributes 与WebSocket会话关联的属性
     * @return 如果允许握手继续进行，则返回true；否则返回false
     */
    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Map<String, Object> attributes) {
        try {
            // 握手只认连接票据：URL 上不再出现长期令牌，避免它被写进访问日志。
            // 原先的「无票据则回退到上下文登录态」分支已拆除——前端改造完毕后
            // 该分支永不命中，却让凭据仍能走 URL，本次安全改造的目标会落空。
            String ticket = ServletUtils.getParameter(ConnectionTicketService.PARAM);
            String ticketToken = connectionTicketService.resolve(ticket, "websocket");
            if (ticketToken == null) {
                throw NotLoginException.newInstance(StpUtil.getLoginType(),
                    "-101", "缺少有效连接票据",
                    null);
            }
            LoginUser loginUser = LoginHelper.getLoginUser(ticketToken);
            if (loginUser == null) {
                // 不传 ticketToken：它会被拼进 message 并写进日志，等于泄露握手凭据
                throw NotLoginException.newInstance(StpUtil.getLoginType(),
                    "-101", "登录状态已失效",
                    null);
            }

            // 解决 ws 不走 mvc 拦截器问题(cloud 版本不受影响)
            // 检查 header 与 param 里的 clientid 与 token 里的是否一致。
            // 票据握手时请求上下文里没有 Authorization，Sa-Token 取不到 token，
            // 这段校验会自然跳过；真正的凭证校验已经在上面的票据 + LoginUser 完成，
            // 这里只是防止「拿 A 客户端的票据冒充 B 客户端」的多余防线。
            String headerCid = ServletUtils.getRequest().getHeader(LoginHelper.CLIENT_KEY);
            String paramCid = ServletUtils.getParameter(LoginHelper.CLIENT_KEY);
            String clientId = null;
            try {
                clientId = StpUtil.getExtra(LoginHelper.CLIENT_KEY).toString();
            } catch (Exception e) {
                // extra扩展不可用（含票据握手这种无 token 上下文的场景），跳过clientID验证
                log.trace("Sa-Token extra扩展不可用，跳过clientID验证: {}", e.getMessage());
            }

            if (clientId != null && !clientId.equals(headerCid) && !clientId.equals(paramCid)) {
                // token 无效。不把 token 传进异常：NotLoginException 会把它拼到 message 里，
                // 而下面按 message 打日志，等于把完整 access token 写进日志文件
                throw NotLoginException.newInstance(StpUtil.getLoginType(),
                    "-100", "客户端ID与Token不匹配",
                    null);
            }

            // 连接限流检查
            String clientIp = getClientIp(request);
            if (!WebSocketConnectionLimiter.allowConnection(loginUser.getUserId(), clientIp)) {
                log.warn("WebSocket 连接被限流拒绝: userId={}, ip={}", loginUser.getUserId(), clientIp);
                WebSocketMonitor.recordRateLimitRejection();
                return false;
            }

            attributes.put(LOGIN_USER_KEY, loginUser);
            attributes.put("clientIp", clientIp);
            
            String instanceParam = ServletUtils.getParameter("instanceId");
            String resolvedInstanceId = resolveClientInstanceId(instanceParam);
            if (resolvedInstanceId == null) {
                log.warn("WebSocket 握手拒绝：客户端未提供有效 instanceId，且配置要求强制传入");
                return false;
            }
            attributes.put(INSTANCE_ID_KEY, resolvedInstanceId);
            return true;
        } catch (NotLoginException e) {
            // 握手认证拒绝（缺票据/票据过期/登录态失效）是客户端凭据问题而非服务端故障，
            // 与 SSE/Redis-WS 握手同口径记 WARN，避免未带票据的探测或断线重连刷 ERROR。
            log.warn("WebSocket 认证失败'{}',无法访问系统资源", e.getMessage());
            return false;
        }
    }

    /**
     * 获取客户端真实 IP
     * 新增：支持代理场景
     */
    private String getClientIp(ServerHttpRequest request) {
        if (request instanceof ServletServerHttpRequest servletRequest) {
            var httpRequest = servletRequest.getServletRequest();
            String ip = httpRequest.getHeader("X-Forwarded-For");
            if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
                ip = httpRequest.getHeader("X-Real-IP");
            }
            if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
                ip = httpRequest.getRemoteAddr();
            }
            // X-Forwarded-For 可能包含多个 IP，取第一个
            if (ip != null && ip.contains(",")) {
                ip = ip.split(",")[0].trim();
            }
            return ip;
        }
        return "unknown";
    }

    /**
     * WebSocket握手成功后执行的后置处理方法
     *
     * @param request   WebSocket握手请求
     * @param response  WebSocket握手响应
     * @param wsHandler WebSocket处理程序
     * @param exception 握手过程中可能出现的异常
     */
    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Exception exception) {
        // 在这个方法中可以执行一些握手成功后的后续处理逻辑，比如记录日志或者其他操作
    }

    /**
     * 校验前端传入的标签页实例 ID；根据配置决定是拒绝握手还是服务端生成 UUID。
     */
    private String resolveClientInstanceId(String raw) {
        if (StringUtils.isBlank(raw)) {
            if (Boolean.TRUE.equals(webSocketProperties.getRequireInstanceId())) {
                return null; // 返回 null 表示拒绝握手
            }
            return UUID.randomUUID().toString();
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 128) {
            if (Boolean.TRUE.equals(webSocketProperties.getRequireInstanceId())) {
                return null;
            }
            return UUID.randomUUID().toString();
        }
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            boolean allowed = (c >= 'a' && c <= 'z')
                || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9')
                || c == '-' || c == '_';
            if (!allowed) {
                if (Boolean.TRUE.equals(webSocketProperties.getRequireInstanceId())) {
                    return null;
                }
                return UUID.randomUUID().toString();
            }
        }
        return trimmed;
    }

}
