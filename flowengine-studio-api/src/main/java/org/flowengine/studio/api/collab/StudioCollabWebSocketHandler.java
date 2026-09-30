package org.flowengine.studio.api.collab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.StudioCollabApplicationService;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * /studio/collab 文本帧：op 可靠转发，presence 可丢。
 * 20260920-chenweihua
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StudioCollabWebSocketHandler extends TextWebSocketHandler {

    private final StudioCollabApplicationService collabService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ConcurrentHashMap<String, Set<WebSocketSession>> rooms = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String projectId = attr(session, "projectId");
        String userId = attr(session, "userId");
        String name = attr(session, "name");
        if (projectId.isEmpty() || userId.isEmpty()) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        String role = collabService.openMember(projectId, userId, name, attr(session, "shareRole"));
        session.getAttributes().put("role", role);
        rooms.computeIfAbsent(projectId, key -> ConcurrentHashMap.newKeySet()).add(session);
        ObjectNode hello = collabService.openRoom(projectId, parseSinceSeq(attr(session, "sinceSeq")));
        hello.put("role", role);
        send(session, hello.toString());
        ObjectNode join = objectMapper.createObjectNode();
        join.put("t", "join");
        join.put("userId", userId);
        join.put("name", name);
        join.put("role", role);
        broadcast(projectId, join.toString(), session);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String projectId = attr(session, "projectId");
        String userId = attr(session, "userId");
        String role = attr(session, "role");
        // 这里不再按帧长直接 return。旧写法把超大帧静默丢掉，客户端既收不到 reject 也收不到 ack，
        // sentIds 里那条 op 永不释放、也不会重发，等于永久丢改动。
        // 帧在进本方法前已被容器整帧读入，这里再做长度拦截也省不下内存，
        // 所以尺寸口径统一交给 StudioCollabApplicationService 的 MAX_OP_CHARS 判，
        // 它返回的是带 clientOpId 的 reject，客户端才知道该回退整体落库。20260929-chenweihua
        JsonNode root = objectMapper.readTree(message.getPayload());
        String type = root.path("t").asText("");
        if ("op".equals(type)) {
            ObjectNode out = collabService.submit(projectId, userId, role, root);
            if ("op".equals(out.path("t").asText())) {
                broadcast(projectId, out.toString(), null);
            } else {
                send(session, out.toString());
            }
            return;
        }
        if ("baseline".equals(type)) {
            collabService.baseline(projectId, root.get("pages"));
            ObjectNode snapshot = collabService.openRoom(projectId);
            broadcast(projectId, snapshot.toString(), null);
            return;
        }
        if ("flush".equals(type)) {
            // 显式落库：客户端点「保存」或「预览」时要求立刻把房间内存页压实进库，
            // 并等这条 ack 才继续。20260930-chenweihua：
            // 协作期间整页内容只在服务端内存，靠定时压实最快也要 COMPACT_DELAY_MS 才落库，
            // 不等就打开预览，预览页读库读到的必然是几秒前的旧内容。
            // 这里必须等写库真正返回后再回帧 —— ack 就是「服务器已持久化」的凭证。
            long seq = collabService.compactNow(projectId);
            ObjectNode ack = objectMapper.createObjectNode();
            ack.put("t", "flushAck");
            ack.put("requestId", root.path("requestId").asText(""));
            ack.put("seq", seq);
            ack.put("persisted", seq >= 0);
            send(session, ack.toString());
            return;
        }
        if ("share".equals(type)) {
            if (!"owner".equals(role) && !"editor".equals(role)) {
                return;
            }
            send(session, collabService.ensureShareLink(projectId).toString());
            return;
        }
        if ("grant".equals(type)) {
            if (!"owner".equals(role)) {
                return;
            }
            String target = root.path("userId").asText("");
            String next = root.path("role").asText("");
            if (!collabService.setMemberRole(projectId, target, next)) {
                return;
            }
            ObjectNode notice = objectMapper.createObjectNode();
            notice.put("t", "member");
            notice.put("userId", target);
            notice.put("role", next);
            broadcast(projectId, notice.toString(), null);
            Set<WebSocketSession> peers = rooms.get(projectId);
            if (peers != null) {
                for (WebSocketSession peer : peers) {
                    if (!target.equals(attr(peer, "userId"))) {
                        continue;
                    }
                    peer.getAttributes().put("role", next);
                    ObjectNode mine = objectMapper.createObjectNode();
                    mine.put("t", "role");
                    mine.put("role", next);
                    send(peer, mine.toString());
                }
            }
            return;
        }
        if ("members".equals(type)) {
            ObjectNode out = objectMapper.createObjectNode();
            out.put("t", "members");
            out.set("members", collabService.listMembers(projectId));
            send(session, out.toString());
            return;
        }
        if ("presence".equals(type) || "view".equals(type)) {
            ((ObjectNode) root).put("userId", userId);
            ((ObjectNode) root).put("name", attr(session, "name"));
            broadcast(projectId, root.toString(), session);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String projectId = attr(session, "projectId");
        Set<WebSocketSession> set = rooms.get(projectId);
        if (set != null) {
            set.remove(session);
            if (set.isEmpty()) {
                rooms.remove(projectId);
                // 没人立刻压实并卸内存房间。20260920-chenweihua
                collabService.releaseRoom(projectId);
            }
        }
        ObjectNode leave = objectMapper.createObjectNode();
        leave.put("t", "leave");
        leave.put("userId", attr(session, "userId"));
        broadcast(projectId, leave.toString(), null);
    }

    private void broadcast(String projectId, String json, WebSocketSession except) {
        Set<WebSocketSession> set = rooms.get(projectId);
        if (set == null) {
            return;
        }
        TextMessage message = new TextMessage(json);
        for (WebSocketSession session : set) {
            if (session == except || !session.isOpen()) {
                continue;
            }
            send(session, message);
        }
    }

    private void send(WebSocketSession session, String json) {
        send(session, new TextMessage(json));
    }

    private void send(WebSocketSession session, TextMessage message) {
        if (!session.isOpen()) {
            return;
        }
        synchronized (session) {
            try {
                session.sendMessage(message);
            } catch (Exception error) {
                log.warn("[StudioCollab] 发送失败: {}", error.getMessage());
            }
        }
    }

    private static String attr(WebSocketSession session, String key) {
        Object value = session.getAttributes().get(key);
        return value == null ? "" : String.valueOf(value);
    }

    /** 握手 sinceSeq；空或非法返回 null（整份快照）。20260920-chenweihua */
    private static Long parseSinceSeq(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long value = Long.parseLong(raw.trim());
            return value < 0 ? null : value;
        } catch (NumberFormatException error) {
            return null;
        }
    }
}
