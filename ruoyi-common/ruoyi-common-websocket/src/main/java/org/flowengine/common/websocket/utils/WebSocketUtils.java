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
     * 20250515-陈伟华-增强：增加重试机制
     *
     * @param session WebSocket会话
     * @param message 要发送的WebSocket消息对象
     */
    private static void sendMessage(WebSocketSession session, WebSocketMessage<?> message) {
        if (session == null || !session.isOpen()) {
            log.warn("[send] session会话已经关闭");
            return;
        }

        // 20250515-陈伟华-增加重试机制（最多重试 3 次）
        int maxRetries = 3;
        int retryDelay = 100; // 毫秒

        for (int attempt = 0; attempt < maxRetries; attempt++) {
            try {
                synchronized (session) {
                    if (session.isOpen()) {
                        session.sendMessage(message);
                        WebSocketMonitor.recordMessageSent();
                        return; // 发送成功，直接返回
                    }
                }
            } catch (IOException e) {
                if (attempt == maxRetries - 1) {
                    // 最后一次重试失败，记录错误并清理会话
                    log.error("[send] session({}) 发送消息({}) 失败，已重试 {} 次", session.getId(), message, maxRetries, e);
                    WebSocketMonitor.recordSendFailure();
                    unregisterBrokenSession(session);
                } else {
                    // 非最后一次，等待后重试
                    log.warn("[send] session({}) 发送消息失败，第 {} 次重试", session.getId(), attempt + 1);
                    try {
                        Thread.sleep(retryDelay);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            } catch (IllegalStateException e) {
                // 20260722-修复：捕获 Tomcat 在 session 关闭后 writeMessagePart 抛出的 IllegalStateException
                // ("Message will not be sent because the WebSocket session has been closed")。
                // 这是 IOException 之外的另一种发送失败：连接已关闭但 isOpen() 因 race condition 还返回 true。
                // 不重试（连接确实死了），直接清理 session 并降级为 warn（避免刷屏 ERROR 日志）。
                if (e.getMessage() != null && e.getMessage().contains("WebSocket session has been closed")) {
                    log.warn("[send] session({}) 已关闭，跳过发送: {}", session.getId(), e.getMessage());
                    WebSocketMonitor.recordSendFailure();
                    unregisterBrokenSession(session);
                    return;
                }
                // 其他 IllegalStateException 仍视为异常错误，正常记录
                log.error("[send] session({}) 发送消息异常: {}", session.getId(), e.getMessage(), e);
                WebSocketMonitor.recordSendFailure();
                unregisterBrokenSession(session);
                return;
            }
        }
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
