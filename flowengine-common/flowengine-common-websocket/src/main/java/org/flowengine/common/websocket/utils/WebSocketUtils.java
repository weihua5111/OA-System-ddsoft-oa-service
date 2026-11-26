package org.flowengine.common.websocket.utils;

import cn.hutool.core.collection.CollUtil;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.websocket.dto.SessionMetadata;
import org.flowengine.common.websocket.dto.SessionRouteInfo;
import org.flowengine.common.websocket.monitor.WebSocketMonitor;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.websocket.dto.WebSocketMessageDto;
import org.flowengine.common.websocket.holder.WebSocketSessionHolder;
import org.redisson.RedissonShutdownException;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.flowengine.common.websocket.constant.WebSocketConstants.INSTANCE_ID_KEY;
import static org.flowengine.common.websocket.constant.WebSocketConstants.LOGIN_USER_KEY;
import static org.flowengine.common.websocket.constant.WebSocketConstants.WEB_SOCKET_TOPIC;

/**
 * 工具类
 *
 * @author zendwang
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class WebSocketUtils {

    private static final String SESSION_ROUTE_KEY_PREFIX = "websocket:route:";
    private static volatile boolean shuttingDown = false;

    public static void markShuttingDown() {
        shuttingDown = true;
    }

    /**
     * 向指定的WebSocket会话发送消息（集群场景下会查询路由信息）
     *
     * @param sessionKey 要发送消息的用户id
     * @param message    要发送的消息内容
     */
    public static void sendMessage(Long sessionKey, String message) {
        // 先尝试本地发送
        List<WebSocketSession> localSessions = WebSocketSessionHolder.getSessionsForUser(sessionKey);
        if (!localSessions.isEmpty()) {
            for (WebSocketSession session : localSessions) {
                sendMessage(session, message);
            }
            return;
        }

        // 本地没有连接，查询 Redis 路由信息
        List<SessionRouteInfo> routes = getSessionRoutes(sessionKey);
        if (CollUtil.isEmpty(routes)) {
            log.debug("用户 {} 无在线连接", sessionKey);
            return;
        }

        // 按 serverId 分组，通过 Redis 发布到对应节点
        routes.stream()
            .collect(java.util.stream.Collectors.groupingBy(SessionRouteInfo::getServerId))
            .forEach((serverId, routeList) -> {
                if (serverId.equals(ServerIdUtils.getServerId())) {
                    // 本节点，直接发送
                    for (SessionRouteInfo route : routeList) {
                        List<WebSocketSession> sessions = WebSocketSessionHolder.getSessionsForUser(sessionKey);
                        sessions.forEach(s -> sendMessage(s, message));
                    }
                } else {
                    // 其他节点，通过 Redis 发布
                    WebSocketMessageDto dto = new WebSocketMessageDto();
                    dto.setSessionKeys(List.of(sessionKey));
                    dto.setMessage(message);
                    RedisUtils.publish(WEB_SOCKET_TOPIC, dto, consumer -> {
                        log.debug("跨节点推送消息到 serverId: {}, userId: {}", serverId, sessionKey);
                    });
                }
            });
    }

    /**
     * 订阅WebSocket消息主题，并提供一个消费者函数来处理接收到的消息
     *
     * @param consumer 处理WebSocket消息的消费者函数
     */
    public static void subscribeMessage(Consumer<WebSocketMessageDto> consumer) {
        RedisUtils.subscribe(WEB_SOCKET_TOPIC, WebSocketMessageDto.class, consumer);
    }

    /**
     * 发布WebSocket订阅消息
     *
     * @param webSocketMessage 要发布的WebSocket消息对象
     */
    public static void publishMessage(WebSocketMessageDto webSocketMessage) {
        List<Long> unsentSessionKeys = new ArrayList<>();
        // 当前服务内session,直接发送消息
        for (Long sessionKey : webSocketMessage.getSessionKeys()) {
            if (WebSocketSessionHolder.existSession(sessionKey)) {
                WebSocketUtils.sendMessage(sessionKey, webSocketMessage.getMessage());
                continue;
            }
            unsentSessionKeys.add(sessionKey);
        }
        // 不在当前服务内session,发布订阅消息
        if (CollUtil.isNotEmpty(unsentSessionKeys)) {
            WebSocketMessageDto broadcastMessage = new WebSocketMessageDto();
            broadcastMessage.setMessage(webSocketMessage.getMessage());
            broadcastMessage.setSessionKeys(unsentSessionKeys);
            RedisUtils.publish(WEB_SOCKET_TOPIC, broadcastMessage, consumer -> {
                log.info(" WebSocket发送主题订阅消息topic:{} session keys:{} message:{}",
                    WEB_SOCKET_TOPIC, unsentSessionKeys, webSocketMessage.getMessage());
            });
        }
    }

    /**
     * 向所有的WebSocket会话发布订阅的消息(群发)
     *
     * @param message 要发布的消息内容
     */
    public static void publishAll(String message) {
        WebSocketMessageDto broadcastMessage = new WebSocketMessageDto();
        broadcastMessage.setMessage(message);
        RedisUtils.publish(WEB_SOCKET_TOPIC, broadcastMessage, consumer -> {
            log.info("WebSocket发送主题订阅消息topic:{} message:{}", WEB_SOCKET_TOPIC, message);
        });
    }

    /**
     * 向指定的WebSocket会话发送Pong消息
     *
     * @param session 要发送Pong消息的WebSocket会话
     */
    public static void sendPongMessage(WebSocketSession session) {
        sendMessage(session, new PongMessage());
    }

    /**
     * 向指定的WebSocket会话发送文本消息
     *
     * @param session WebSocket会话
     * @param message 要发送的文本消息内容
     */
    public static void sendMessage(WebSocketSession session, String message) {
        sendMessage(session, new TextMessage(message));
    }

    /**
     * 向指定的WebSocket会话发送WebSocket消息对象
     * 20261127-陈伟华-修复 TEXT_PARTIAL_WRITING 发送异常：
     * Tomcat 发送端点的状态机在半包写失败（客户端断网/慢客户端阻塞写）后不会复位，
     * 残留 TEXT_PARTIAL_WRITING 状态，该连接后续任何 sendText 都抛 IllegalStateException。
     * 旧逻辑 IOException 后重试 3 次，重试正好撞上损坏的状态机产生 ERROR；且失败后
     * 只移除映射不 close 连接，客户端收不到关闭帧无法重连，死连接残留。
     * 现改为：发送失败不重试（WebSocket 写失败不可恢复），主动关闭损坏连接促使客户端
     * 重连并清理映射。多线程并发发送已由 ConcurrentWebSocketSessionDecorator 串行化。
     *
     * @param session WebSocket会话
     * @param message 要发送的WebSocket消息对象
     */
    private static void sendMessage(WebSocketSession session, WebSocketMessage<?> message) {
        if (session == null || !session.isOpen()) {
            log.warn("[send] session会话已经关闭");
            return;
        }
        try {
            synchronized (session) {
                if (session.isOpen()) {
                    session.sendMessage(message);
                    WebSocketMonitor.recordMessageSent();
                }
            }
        } catch (IOException | IllegalStateException e) {
            // IO 异常 / 会话已关闭 / 状态机损坏（如 TEXT_PARTIAL_WRITING）均说明连接已不可靠，
            // 不重试，关闭连接并清理映射，降级 warn 避免刷屏 ERROR
            log.warn("[send] session({}) 发送失败，关闭损坏连接: {}", session.getId(), e.getMessage());
            WebSocketMonitor.recordSendFailure();
            closeAndUnregister(session);
        }
    }

    /**
     * 20261127-陈伟华-新增：关闭损坏的会话并清理映射。
     * 主动 close 让客户端收到关闭帧后立即重连，避免死连接残留占用资源。
     */
    private static void closeAndUnregister(WebSocketSession session) {
        try {
            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        } catch (Exception ignored) {
            // 关闭失败不影响后续映射清理
        }
        unregisterBrokenSession(session);
    }

    private static void unregisterBrokenSession(WebSocketSession session) {
        try {
            Object userObj = session.getAttributes().get(LOGIN_USER_KEY);
            Object instanceObj = session.getAttributes().get(INSTANCE_ID_KEY);
            if (userObj instanceof LoginUser loginUser && instanceObj instanceof String instanceId) {
                WebSocketSessionHolder.removeSession(loginUser.getUserId(), instanceId);
                removeSessionRoute(loginUser.getUserId(), instanceId);
            }
        } catch (Exception ex) {
            log.warn("[send] 清理失效会话映射失败: {}", ex.getMessage());
        }
    }

    /**
     * 注册会话路由信息到 Redis（供集群场景下跨节点查询）
     */
    public static void registerSessionRoute(Long userId, String instanceId, String serverId) {
        try {
            SessionRouteInfo route = new SessionRouteInfo();
            route.setUserId(userId);
            route.setInstanceId(instanceId);
            route.setServerId(serverId);
            route.setLastHeartbeat(System.currentTimeMillis() / 1000);

            String key = SESSION_ROUTE_KEY_PREFIX + userId + ":" + instanceId;
            RedisUtils.setCacheObject(key, route, Duration.ofMinutes(5));
        } catch (Exception e) {
            log.warn("注册会话路由信息失败: userId={}, instanceId={}", userId, instanceId, e);
        }
    }

    /**
     * 移除会话路由信息
     */
    public static void removeSessionRoute(Long userId, String instanceId) {
        if (shuttingDown) {
            log.debug("应用关闭中，跳过移除会话路由: userId={}, instanceId={}", userId, instanceId);
            return;
        }
        try {
            String key = SESSION_ROUTE_KEY_PREFIX + userId + ":" + instanceId;
            RedisUtils.deleteObject(key);
        } catch (RedissonShutdownException e) {
            log.debug("Redisson已关闭，忽略移除会话路由: userId={}, instanceId={}", userId, instanceId);
        } catch (Exception e) {
            log.warn("移除会话路由信息失败: userId={}, instanceId={}", userId, instanceId, e);
        }
    }

    /**
     * 获取用户的所有会话路由信息
     */
    public static List<SessionRouteInfo> getSessionRoutes(Long userId) {
        try {
            String pattern = SESSION_ROUTE_KEY_PREFIX + userId + ":*";
            List<String> keys = new ArrayList<>(RedisUtils.keys(pattern));
            if (CollUtil.isEmpty(keys)) {
                return List.of();
            }
            return keys.stream()
                .map(key -> RedisUtils.getCacheObject(key))
                .filter(obj -> obj instanceof SessionRouteInfo)
                .map(obj -> (SessionRouteInfo) obj)
                .toList();
        } catch (Exception e) {
            log.warn("获取会话路由信息失败: userId={}", userId, e);
            return List.of();
        }
    }
}
