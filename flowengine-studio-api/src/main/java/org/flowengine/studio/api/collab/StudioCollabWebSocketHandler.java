package org.flowengine.studio.api.collab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
    /** 房间级串行发送队列：op 帧 fan-out 经它保证房间内总序（见 G5-3）。20261001-chenweihua */
    private final ConcurrentHashMap<String, ExecutorService> roomSenders = new ConcurrentHashMap<>();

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
        // 先把房间现有的人一次性发给新人：名单以服务端 join/leave 为权威，
        // 新人不必靠「对方下一次移动光标」才知道房间里还有谁。20261001-chenweihua
        send(session, buildRoster(projectId, session).toString());
    }

    /**
     * 房间在线名单：本房间里其他会话的身份 + 最近一次位置/视角。
     *
     * <p>20261001-chenweihua：前端原来用「8 秒内没收到活动就把这个人从名单摘掉」来兜没有 leave 的异常断线，
     * 副作用是对方只要静止 8 秒就从在线名单与画布上消失（人其实还在房里）。
     * 名单的权威改到服务端：join 时补名单、断开时广播 leave，前端不再按活动度过期。
     * 带上最近一次坐标，是为了让对方静止时画布上的光标仍停在最后位置而不是消失。
     */
    private ObjectNode buildRoster(String projectId, WebSocketSession self) {
        ObjectNode roster = objectMapper.createObjectNode();
        roster.put("t", "roster");
        ArrayNode peers = roster.putArray("peers");
        Set<WebSocketSession> set = rooms.get(projectId);
        if (set == null) {
            return roster;
        }
        for (WebSocketSession peer : set) {
            if (peer == self || !peer.isOpen()) {
                continue;
            }
            ObjectNode item = objectMapper.createObjectNode();
            Object stored = peer.getAttributes().get("presence");
            if (stored instanceof ObjectNode presence) {
                item.setAll(presence.deepCopy());
            }
            // 身份字段以会话属性为准，不信任 presence 帧里前端自报的 userId/name
            item.put("userId", attr(peer, "userId"));
            item.put("name", attr(peer, "name"));
            item.put("role", attr(peer, "role"));
            peers.add(item);
        }
        return roster;
    }

    /**
     * 记住这个会话最近一次位置/视角，供 buildRoster 使用。
     * 只留前端 notePeer 需要的字段：presence 帧带真实光标坐标，view 帧只带视角。20261001-chenweihua
     */
    private void rememberPresence(WebSocketSession session, String type, ObjectNode frame) {
        ObjectNode state = session.getAttributes().get("presence") instanceof ObjectNode stored
                ? stored
                : objectMapper.createObjectNode();
        if (frame.hasNonNull("color")) {
            state.put("color", frame.get("color").asText());
        }
        if ("presence".equals(type)) {
            state.put("x", frame.path("x").asDouble(0));
            state.put("y", frame.path("y").asDouble(0));
            state.put("pageId", frame.path("pageId").asText(""));
            state.put("hasCursor", true);
        } else {
            if (frame.hasNonNull("pageId")) {
                state.put("pageId", frame.get("pageId").asText());
            }
            // 只发过视角、没发过光标的人：拿视角坐标占位，但 hasCursor 仍为 false，画布上不画光标
            if (!state.has("x")) {
                state.put("x", frame.path("x").asDouble(0));
                state.put("y", frame.path("y").asDouble(0));
            }
            ObjectNode view = state.has("view") && state.get("view").isObject()
                    ? (ObjectNode) state.get("view")
                    : state.putObject("view");
            view.put("x", frame.path("x").asDouble(0));
            view.put("y", frame.path("y").asDouble(0));
            view.put("zoom", frame.path("zoom").asDouble(1));
            view.put("pageId", frame.path("pageId").asText(""));
        }
        session.getAttributes().put("presence", state);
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
                // G5-3：op fan-out 必须经房间级串行队列发送，否则并发提交下
                // 不同 session 收到同一批 op 的顺序按 TCP 逐条保证、跨条不保证，
                // 快一点的客户端可能先看到 seq=N+1 再看到 seq=N，前端 seq 单调校验直接崩。
                // 20261001-chenweihua
                broadcastOrdered(projectId, out.toString(), null);
            } else {
                send(session, out.toString());
            }
            return;
        }
        if ("baseline".equals(type)) {
            collabService.baseline(projectId, root.get("pages"));
            ObjectNode snapshot = collabService.openRoom(projectId);
            // 基线快照必须排在房间队列里，保证它不会插到仍在途的 op 之前。
            broadcastOrdered(projectId, snapshot.toString(), null);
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
            // 角色变更也走房间队列：与 op 同序，避免角色已变、旧 op 还在途。
            broadcastOrdered(projectId, notice.toString(), null);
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
            // 存一份最近状态：后进房的人靠 buildRoster 拿到它，静止的成员才不会「不在名单里」
            rememberPresence(session, type, (ObjectNode) root);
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
                // 房间没人了：回收发送线程，避免大量一次性房间各自占一个线程。
                ExecutorService sender = roomSenders.remove(projectId);
                if (sender != null) {
                    sender.shutdown();
                }
                // 没人立刻压实并卸内存房间。20260920-chenweihua
                collabService.releaseRoom(projectId);
            }
        }
        ObjectNode leave = objectMapper.createObjectNode();
        leave.put("t", "leave");
        leave.put("userId", attr(session, "userId"));
        broadcast(projectId, leave.toString(), null);
    }

    /**
     * 取房间串行发送线程（懒创建）。op/baseline/member/join/leave 等需要总序的帧都走这里。
     * 单线程 daemon：队列只是「排序点」，同一房间的帧按入队顺序发出，顺序语义优先于吞吐。
     * 20261001-chenweihua
     */
    private ExecutorService senderFor(String projectId) {
        return roomSenders.computeIfAbsent(projectId, id -> Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "studio-collab-send-" + id);
            thread.setDaemon(true);
            return thread;
        }));
    }

    /** 经房间队列串行广播：同一房间内的帧到达顺序 = 入队顺序（总序）。20261001-chenweihua */
    private void broadcastOrdered(String projectId, String json, WebSocketSession except) {
        Set<WebSocketSession> set = rooms.get(projectId);
        if (set == null) {
            return;
        }
        TextMessage message = new TextMessage(json);
        senderFor(projectId).execute(() -> {
            for (WebSocketSession session : set) {
                if (session == except || !session.isOpen()) {
                    continue;
                }
                send(session, message);
            }
        });
    }

    /**
     * 直接在当前线程广播：只用于 presence/view 这类「丢了可接受、乱序无感」的帧。
     * 高频路径不进队列，避免排队线程拖慢总序帧；G5-3。20261001-chenweihua
     */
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
