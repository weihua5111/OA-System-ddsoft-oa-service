package org.flowengine.oaproject.task.application.ws;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 实时协同 WebSocket 处理器（B-P3-04）
 *
 * <p>协议：UTF-8 JSON 帧，字段 {type, taskId, userId, name, data}。
 * - join/leave：加入/离开任务订阅；join 后向同任务广播 presence 在线列表；
 * - presence / cursor / edit / event：透传给同任务其他在线会话，由前端协作层合并与裁决。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Component
public class CollabTaskWsHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(CollabTaskWsHandler.class);

    private final CollabTaskWsSessionRegistry registry;
    private final ObjectMapper objectMapper;

    public CollabTaskWsHandler(CollabTaskWsSessionRegistry registry, ObjectMapper objectMapper) {
        this.registry = registry;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        JsonNode root;
        try {
            root = objectMapper.readTree(message.getPayload());
        } catch (Exception e) {
            send(session, frame("error", null, "非法消息", null));
            return;
        }
        String type = text(root, "type");
        String taskId = text(root, "taskId");

        switch (type == null ? "" : type) {
            case CollabTaskWsConstants.TYPE_JOIN -> onJoin(session, taskId, root);
            case CollabTaskWsConstants.TYPE_LEAVE -> onLeave(session);
            default -> onBroadcast(session, taskId, root);
        }
    }

    private void onJoin(WebSocketSession session, String taskId, JsonNode root) {
        if (taskId == null || taskId.isBlank()) {
            send(session, frame("error", null, "taskId 不能为空", null));
            return;
        }
        // 以握手鉴权写入的服务端身份为准（C6），不信任客户端消息自报的 userId/name
        Object uidAttr = session.getAttributes().get(CollabTaskWsConstants.ATTR_UID);
        // 先退出旧订阅，避免串任务
        registry.leave(session);
        registry.join(taskId, session);
        // 向本人回执加入成功 + 在线清单
        send(session, frame(CollabTaskWsConstants.TYPE_PRESENCE, taskId,
                uidAttr == null ? null : String.valueOf(uidAttr),
                List.of("joined")));
        dispatchPresence(taskId, root);
    }

    private void onLeave(WebSocketSession session) {
        String taskId = registry.leave(session);
        if (taskId != null) {
            dispatchPresence(taskId, null);
        }
    }

    private void onBroadcast(WebSocketSession session, String taskId, JsonNode root) {
        if (taskId == null || taskId.isBlank()) {
            return;
        }
        String type = text(root, "type");
        JsonNode data = root.get("data");
        registry.broadcast(taskId, frame(type, taskId, userName(root), data), session);
    }

    private void dispatchPresence(String taskId, JsonNode root) {
        Map<String, Object> presence = presenceOf(taskId);
        registry.broadcast(taskId, frame(CollabTaskWsConstants.TYPE_PRESENCE, taskId,
                root == null ? null : userName(root), presence), null);
    }

    /** 任务在线列表 {onlineCount, taskId}。 */
    private Map<String, Object> presenceOf(String taskId) {
        List<WebSocketSession> sessions = registry.onlineSessions(taskId);
        return Map.of(
                "taskId", taskId,
                "onlineCount", sessions.size()
        );
    }

    private String frame(String type, String taskId, String name, Object data) {
        try {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("type", type);
            if (taskId != null) {
                m.put("taskId", taskId);
            }
            if (name != null) {
                m.put("name", name);
            }
            if (data != null) {
                m.put("data", data);
            }
            return objectMapper.writeValueAsString(m);
        } catch (Exception e) {
            return "{\"type\":\"error\"}";
        }
    }

    private void send(WebSocketSession session, String payload) {
        try {
            synchronized (session) {
                session.sendMessage(new TextMessage(payload));
            }
        } catch (Exception e) {
            log.warn("[B-P3-04] ws send failed", e);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }

    private static String userName(JsonNode root) {
        return text(root, "name");
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        registry.leave(session);
        super.afterConnectionClosed(session, status);
    }
}