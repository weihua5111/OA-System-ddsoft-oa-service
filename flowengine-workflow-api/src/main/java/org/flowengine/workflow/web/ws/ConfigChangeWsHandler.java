package org.flowengine.workflow.web.ws;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * v3.0 配置变更 WS 端点 —— /ws/config?modelId=&procVersion=
 *
 * <p>订阅 Redis Pub/Sub 的频道 {@code config:{modelId}:{procVersion}}，把消息转发给本实例的所有客户端。
 * <p>支持多客户端按不同 (modelId, procVersion) 订阅，互不串台。
 *
 * <p>URL 格式：
 * <pre>
 * ws://host/ws/config?modelId=12345&procVersion=8
 * </pre>
 *
 * <p>服务端推送 JSON 示例：
 * <pre>
 * { "type": "PATCH_APPLIED", "modelId": 12345, "procVersion": 8,
 *   "stepId": "Activity_xxx", "newRevision": 14, "newEtag": "uuid",
 *   "authorId": "user_xxx", "payload": {...} }
 * </pre>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Component
public class ConfigChangeWsHandler extends TextWebSocketHandler implements MessageListener {

    private static final Logger log = LoggerFactory.getLogger(ConfigChangeWsHandler.class);

    /** channel -> 该频道下所有 WS 会话 */
    private final Map<String, Set<WebSocketSession>> channelSessions = new ConcurrentHashMap<>();

    private final ObjectMapper objectMapper;

    public ConfigChangeWsHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    // ============ WebSocket 生命周期 ============

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        ChannelKey key = parseChannelKey(session.getUri());
        if (key == null) {
            session.close(CloseStatus.BAD_DATA.withReason("缺少 modelId/procVersion"));
            return;
        }
        channelSessions.computeIfAbsent(key.channel(), k -> ConcurrentHashMap.newKeySet())
            .add(session);
        log.info("WS connected: sessionId={}, channel={}", session.getId(), key.channel());

        // 发送 hello
        sendJson(session, Map.of(
            "type", "CONNECTED",
            "channel", key.channel(),
            "modelId", key.modelId(),
            "procVersion", key.procVersion()
        ));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        ChannelKey key = parseChannelKey(session.getUri());
        if (key != null) {
            Set<WebSocketSession> sessions = channelSessions.get(key.channel());
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    channelSessions.remove(key.channel());
                }
            }
        }
        log.info("WS closed: sessionId={}, status={}", session.getId(), status);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        // 心跳：客户端发 PING，服务端回 PONG
        String body = message.getPayload();
        if ("PING".equalsIgnoreCase(body)) {
            sendJson(session, Map.of("type", "PONG"));
        }
    }

    // ============ Redis Pub/Sub 订阅 ============

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String channel = new String(message.getChannel());
        String body = new String(message.getBody());
        Set<WebSocketSession> sessions = channelSessions.get(channel);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        log.debug("WS broadcast: channel={}, sessionCount={}, bodySize={}",
            channel, sessions.size(), body.length());

        for (WebSocketSession session : sessions) {
            try {
                if (session.isOpen()) {
                    synchronized (session) {
                        session.sendMessage(new TextMessage(body));
                    }
                }
            } catch (Exception e) {
                log.warn("Failed to send WS message to sessionId={}, err={}",
                    session.getId(), e.getMessage());
            }
        }
    }

    // ============ 工具 ============

    private ChannelKey parseChannelKey(URI uri) {
        if (uri == null || uri.getQuery() == null) return null;
        String query = uri.getQuery();
        Long modelId = null;
        Integer procVersion = null;
        for (String kv : query.split("&")) {
            String[] parts = kv.split("=", 2);
            if (parts.length != 2) continue;
            try {
                switch (parts[0]) {
                    case "modelId"     -> modelId = Long.parseLong(parts[1]);
                    case "procVersion" -> procVersion = Integer.parseInt(parts[1]);
                }
            } catch (NumberFormatException ignored) {}
        }
        if (modelId == null || procVersion == null) return null;
        return new ChannelKey(modelId, procVersion);
    }

    private void sendJson(WebSocketSession session, Object payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            synchronized (session) {
                session.sendMessage(new TextMessage(json));
            }
        } catch (Exception e) {
            log.warn("Failed to send WS hello: {}", e.getMessage());
        }
    }

    private record ChannelKey(Long modelId, Integer procVersion) {
        String channel() {
            return "config:" + modelId + ":" + procVersion;
        }
    }
}