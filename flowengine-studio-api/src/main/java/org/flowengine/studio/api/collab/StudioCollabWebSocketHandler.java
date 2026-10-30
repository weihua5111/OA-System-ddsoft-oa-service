package org.flowengine.studio.api.collab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.StudioCollabApplicationService;
import org.flowengine.studio.domain.collab.CollabEditLock;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * /studio/collab 文本帧：op 可靠转发，presence 可丢。
 *
 * <p>页面独占相关的三种帧：claim（上行，抢占某页编辑权）、claimed（下行，抢占成功回执）、
 * readonly（下行，本页归他人、你转只读）、unlocked（下行，广播本页已释放）。
 * 20261030-chenweihua
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StudioCollabWebSocketHandler extends TextWebSocketHandler {

    /**
     * 会改动文档内容的帧类型，受页面独占约束。
     *
     * <p>只有 op。逐帧核过另外两个写向动作：
     * <ul>
     *   <li>baseline 载荷是整份 pages 数组、不含 pageId，拿不到按页判定的依据；
     *       而且它自身已有保护 —— 房间非空时直接 return（见 StudioCollabApplicationService
     *       的 baseline），只在房间空时初始化，不会覆盖任何已有页。
     *   <li>flush 是把房间内存压实入库的落库动作，不携带页面内容，也不改谁持有编辑权。
     * </ul>
     * presence / view / ping 是展示与心跳帧，多人各看各的，本就不该互斥。
     * 20261006-chenweihua
     */
    private static final Set<String> WRITABLE_TYPES = Set.of("op");

    /**
     * 会占用页面编辑权的 op kind —— 即真正改动文档内容的那几个。
     *
     * <p>与前端的 blockedLocal 对齐：那边只对 content 判页占用、comment 直接放行，
     * 两边口径必须一致，否则会出现「前端放行、服务端拦下」的错配 ——
     * 用户只是想留评论，却收到 readonly 帧并把自己的页锁死。20261006-chenweihua
     *
     * <p>清单来自 CollabApplier 实际支持的 kind，减去两个 comment.*。
     * 前端还会发 page.upsert / page.delete / document.patch，但它们在 CollabApplier 里
     * 走default 分支返回 reject（见该类），且 page 级操作传的是空 pageId、不占页，
     * 故不在此列 —— 列进来只会让锁与实际可写性脱节。
     *
     * <p>新增 kind 时务必同步前端 core/collab/apply.ts 的 kind 清单，两边漏一个就会失配。
     */
    private static final Set<String> CLAIMING_KINDS = Set.of(
            "node.patch",
            "node.upsert",
            "node.delete",
            "page.patch"
    );

    private final StudioCollabApplicationService collabService;
    /** 页面级编辑独占。规则在领域层，本类只做帧拦截与回帧，不含判定规则。20261006-chenweihua */
    private final CollabEditLock editLock;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ConcurrentHashMap<String, Set<WebSocketSession>> rooms = new ConcurrentHashMap<>();
    /** 房间级串行发送队列：op 帧 fan-out 经它保证房间内总序（见 G5-3）。20261001-chenweihua */
    private final ConcurrentHashMap<String, ExecutorService> roomSenders = new ConcurrentHashMap<>();
    /**
     * 各会话通过 claim 帧显式抢占到的页：sessionId → pageId 集合。
     *
     * <p>为什么要把「提权」记在这里，而不是直接看它是否持有页锁：op 路径是
     * 先 {@code acquire} 占页、后 {@code submit} 校角色，若以「持有页锁」为准，
     * 任何 viewer 只要发出一条内容 op 就能顺手拿到整页写权限 —— 那是绕过产品权限模型的提权。
     * 记在显式的 claim 动作上，权限只在用户点了「抢占编辑权」之后才放开，且只放这一页。
     * 20261030-chenweihua
     *
     * <p>键是会话 id（不是 userId）：与页锁同口径，同一用户两个标签页算两个人。
     * 条目只随会话断开回收（见 afterConnectionClosed），被顶掉时该页即时摘除。
     */
    private final ConcurrentHashMap<String, Set<String>> claimedPages = new ConcurrentHashMap<>();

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
        // 内容帧的页号嵌在 op 对象内、不在帧顶层。读错位置会取到空串，
        // canWrite 会把它当「无页号的帧」直接放行，锁就形同虚设。20261006-chenweihua
        // 20261030-chenweihua：提到方法级，因为下面 submit 那一支的提权判定（roleForWrite）也要用同一个页号。
        String opPageId = root.path("op").path("pageId").asText("");
        // 页面级独占：改这一页的人必须是该页的持有者。拦截放在 submit 之前 ——
        // 让被拦的 op 根本不进房间，客户端收到 readonly 后自己回退本地改动。
        // 只拦写帧：presence / view 是展示态，多人各看各的，不该互斥。
        // 20261006-chenweihua
        if (WRITABLE_TYPES.contains(type)) {
            JsonNode op = root.path("op");
            // 只有改内容的 op 才占页。评论不进锁：留评论不覆盖对方的内容，
            // 若评论也占页，用户只是想批注却会把自己的页锁死。20261006-chenweihua
            boolean claimsPage = CLAIMING_KINDS.contains(op.path("kind").asText(""));
            if (claimsPage) {
                CollabEditLock.Verdict verdict = editLock.canWrite(projectId, opPageId, session.getId(), this::isSessionAlive);
                // 判定里清掉了陈旧锁（持有者已离线）→ 这一页当场可写。
                // 必须广播解除：那些会话正是因此前收到 readonly 而卡在只读的，
                // 不通知它们就等于让页面在无人编辑时也一直只读。20261006-chenweihua
                if (!verdict.releasedPages().isEmpty()) {
                    broadcastUnlocked(projectId, verdict.releasedPages());
                }
                if (!verdict.writable()) {
                    send(session, readonlyFrame(session, projectId, opPageId).toString());
                    return;
                }
            }
            // 放行即占位：从这一帧起该页归这个会话，直到它断开。
            // 没占到也没拦住的情况只可能是并发抢锁的同一瞬间，那一帧按抢到的结果为准。
            if (claimsPage) {
                editLock.acquire(projectId, opPageId, session.getId());
            }
        }
        if ("claim".equals(type)) {
            // 抢占帧的页号在帧顶层（与 presence / view 同位置），别和 op 的嵌层写法混用。
            // 不做角色门槛：产品口径是「房间成员皆可抢」，身份已在握手 ticket 里核过。
            claimEditLock(session, projectId, root.path("pageId").asText(""));
            return;
        }
        if ("op".equals(type)) {
            ObjectNode out = collabService.submit(projectId, userId, roleForWrite(session, opPageId, role), root);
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
            String requestId = root.path("requestId").asText("");
            long seq;
            boolean persisted;
            try {
                seq = collabService.compactNow(projectId);
                persisted = seq >= 0;
            } catch (Exception e) {
                // 20261007-chenweihua：异常只进入统一日志，避免标准输出和堆栈脱离 trace 采集。
                log.error("[StudioCollab] flush 处理异常: projectId={}, requestId={}, error={}",
                        projectId, requestId, e.getMessage(), e);
                seq = -1;
                persisted = false;
            }
            ObjectNode ack = objectMapper.createObjectNode();
            ack.put("t", "flushAck");
            ack.put("requestId", requestId);
            ack.put("seq", seq);
            ack.put("persisted", persisted);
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
                // 房间空了，该项目的页锁也一并回收，避免长期运行累积无用条目。
                // 此刻没有别的会话，无人需要被通知解除。20261006-chenweihua
                editLock.releaseProject(projectId);
            }
        }
        // 无论房间是否已空都要释放这个会话占的页 —— 他可能占着某一页，
        // 而房间里还有别人在看着那一页。放在 if 外面，否则会漏掉这种常见情形。
        // 释放后必须广播解除帧：被解除的那些页面是靠 readonly 帧转只读的，
        // 只在「自己的写入被受理」时才解除，而它们写不了 —— 于是会永久卡在只读。20261006-chenweihua
        // 提权记录与会话同生命周期：会话不会再回来，这里的集合留着就是泄漏。20261030-chenweihua
        claimedPages.remove(session.getId());
        List<String> released = editLock.releaseAll(projectId, session.getId());
        broadcastUnlocked(projectId, released);
        ObjectNode leave = objectMapper.createObjectNode();
        leave.put("t", "leave");
        leave.put("userId", attr(session, "userId"));
        broadcast(projectId, leave.toString(), null);
    }

    /**
     * 广播「这些页的编辑权已释放」，客户端据此撤掉只读标记。
     *
     * <p>走房间队列而不是直接广播：解除必须排在仍在途的 op 之后，否则客户端可能在
     * 同一次渲染里先看到「本页可写」、再收到对方那条还没落地的 op，闪一下又被覆盖回去。
     * 20261006-chenweihua
     */
    private void broadcastUnlocked(String projectId, List<String> pageIds) {
        for (String pageId : pageIds) {
            if (pageId.isEmpty()) {
                continue;
            }
            ObjectNode frame = objectMapper.createObjectNode();
            frame.put("t", "unlocked");
            frame.put("pageId", pageId);
            broadcastOrdered(projectId, frame.toString(), null);
        }
    }

    /**
     * 抢占某页编辑权：换主 → 通知被顶的人 → 给抢占者回执。
     *
     * <p>被顶的人只「定向」通知，不广播 readonly：那个帧的语义是「你写这一页被拒了」，
     * 广播给全房间等于让所有人都以为自己被踢成了只读。
     *
     * <p>两条回帧都必须排进房间串行队列（见 {@link #sendOrderedTo}），不能就地直发：
     * 抢占帧与它要越过的那些 op 来自不同连接，直发会插到对方已受理的 op 之前，
     * 于是被抢者先收到「你已只读」、随后才收到自己那几条改动的 ack —— 这个顺序在本机
     * 不可能出现，前端会拿着过期基线继续改。20261030-chenweihua
     */
    private void claimEditLock(WebSocketSession session, String projectId, String pageId) {
        if (pageId.isEmpty()) {
            // 没有页号就无从谈「抢哪一页」；回执也不能发 —— 前端等的是带页号的 claimed
            return;
        }
        String evicted = editLock.forceAcquire(projectId, pageId, session.getId());
        if (evicted != null) {
            // 被顶的人要同时丢掉这页的提权记录，否则它后续的角色仍被放大成 editor
            Set<String> lost = claimedPages.get(evicted);
            if (lost != null) {
                lost.remove(pageId);
            }
            // 此刻 owner 已是抢占者，复用 readonlyFrame 就能让对方看清「是谁把本页拿走的」
            sendOrderedTo(projectId, readonlyFrame(session, projectId, pageId).toString(), evicted);
        }
        claimedPages.computeIfAbsent(session.getId(), key -> ConcurrentHashMap.newKeySet()).add(pageId);
        ObjectNode ack = objectMapper.createObjectNode();
        ack.put("t", "claimed");
        ack.put("pageId", pageId);
        sendOrderedTo(projectId, ack.toString(), session.getId());
    }

    /**
     * 交给应用层判权限的角色：本会话显式抢占过这一页，就按 editor 判。
     *
     * <p>只在 submit 这一处放大，不改会话属性里的 role：那是成员表里的真实角色，
     * 分享链接、成员名单、grant 判定都得照它来。放大的范围由 pageId 限定 ——
     * 换一页、或者这一页再被别人抢走，立刻回到原角色。20261030-chenweihua
     */
    private String roleForWrite(WebSocketSession session, String pageId, String role) {
        Set<String> pages = claimedPages.get(session.getId());
        // claimedPages 从不存空串页号，所以无页号的帧天然走原角色
        return pages != null && pages.contains(pageId) ? "editor" : role;
    }

    /**
     * 定向发一帧，但仍排进房间串行队列。
     *
     * <p>给「只发给某一个人、却必须与在途 op 同序」的控制帧用。直接 send 会插到队列前面，
     * 顺序语义就废了（见 {@link #claimEditLock}）。20261030-chenweihua
     */
    private void sendOrderedTo(String projectId, String json, String sessionId) {
        // 先认人再取队列：房间已经空了时，不该为一条注定发不出去的帧重建发送线程（那线程无人回收）
        WebSocketSession target = sessionOf(projectId, sessionId);
        if (target == null) {
            return;
        }
        TextMessage message = new TextMessage(json);
        senderFor(projectId).execute(() -> send(target, message));
    }

    /** 按会话 id 找到房间里的连接；不在本房间（或已断开被摘掉）返回 null。 */
    private WebSocketSession sessionOf(String projectId, String sessionId) {
        Set<WebSocketSession> set = rooms.get(projectId);
        if (set == null) {
            return null;
        }
        for (WebSocketSession peer : set) {
            if (peer.getId().equals(sessionId)) {
                return peer;
            }
        }
        return null;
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

    /**
     * 会话是否仍在本应用的房间成员表里。供领域层清理陈旧锁时判定持有者是否在线。
     *
     * <p>以 rooms 成员关系为准，而不是直接问 {@code session.isOpen()}：只有进过 rooms 的
     * 才算本应用的人，对一个陌生 sessionId 问 isOpen 可能拿到别的连接的状态。
     * 20261006-chenweihua
     */
    private boolean isSessionAlive(String sessionId) {
        for (Set<WebSocketSession> set : rooms.values()) {
            for (WebSocketSession session : set) {
                if (session.getId().equals(sessionId)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 回一条「本页已有人编辑」帧，客户端据此转只读并提示刷新。
     *
     * <p>带上持有者会话 id 与用户名，是为了让提示语能说清是谁在编辑，用户好判断刷新后
     * 能不能马上接着改；拿不到名字时 holder 为空，前端退化成通用文案。
     * 20261006-chenweihua
     */
    private ObjectNode readonlyFrame(WebSocketSession session, String projectId, String pageId) {
        String holderSessionId = editLock.ownerOf(projectId, pageId);
        String holderName = "";
        if (holderSessionId != null) {
            Set<WebSocketSession> set = rooms.get(projectId);
            if (set != null) {
                for (WebSocketSession peer : set) {
                    if (peer.getId().equals(holderSessionId)) {
                        holderName = attr(peer, "name");
                        break;
                    }
                }
            }
        }
        ObjectNode frame = objectMapper.createObjectNode();
        frame.put("t", "readonly");
        frame.put("pageId", pageId);
        frame.put("holder", holderName);
        return frame;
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
