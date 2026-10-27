package org.flowengine.appfa.compat.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaAuth;
import org.flowengine.appfa.compat.common.FaResult;
import org.flowengine.appfa.compat.service.FaImService;
import org.flowengine.appfa.compat.service.FaSseHub;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa IM 传输通道（appfa config/transport.js 调用的路径）。
 *   POST /api/im/message/send、GET /api/im/transport/sse/stream、GET /api/im/transport/poll/messages、
 *   GET /api/im/transport/longpoll/messages、GET /api/im/transport/emqx/health
 * 经 /fa 前缀落到本控制器。send 响应 appfa 判 data.success；poll/longpoll 判 data.success + data.data 数组。
 * <p>
 * 20261027：消息与未读已统一到原生 im_message / im_session，发送/落库/双端推送全部由 {@link FaImService} 完成，
 * 本控制器只负责参数解析与拉取通道。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa")
public class FaImTransportController {

    private final JdbcTemplate jdbcTemplate;
    private final FaImService imService;
    private final FaSseHub sseHub;

    // MQTT/EMQX 集成开关：沿用 oa-service 配置（flowengine.im.mqtt-enabled），默认关闭。
    // 关闭时 health 返回 success:false，appfa TransportManager 判定 emqxAvailable=false，
    // 自动降级 SSE/轮询——与旧后台 emqx disabled 行为一致。
    @Value("${flowengine.im.mqtt-enabled:false}")
    private boolean mqttEnabled;

    @Value("${flowengine.im.mqtt.broker-url:tcp://localhost:1883}")
    private String mqttBrokerUrl;

    /**
     * 发送消息：POST /fa/api/im/message/send
     * body {type,id,cid,content,contentType,timestamp,mine:{id,username,avatar},fileName,fileSize,videoDuration,poster,latitude,longitude,address}
     * 落库到原生 im_message，并同时推 PC 原生通道与 appfa SSE。
     */
    @PostMapping("/api/im/message/send")
    public FaResult send(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        String type = body.get("type") == null ? "friend" : String.valueOf(body.get("type"));
        String targetId = str(body.get("id"));
        String content = str(body.get("content"));
        String contentType = body.get("contentType") == null ? "TEXT" : String.valueOf(body.get("contentType"));
        String cid = str(body.get("cid"));

        // 发送者ID：优先 mine.id（旧后端从 token 解析，appfa body 里也带了），兜底登录态
        String fromId = null;
        Object mine = body.get("mine");
        if (mine instanceof Map<?, ?> mineMap && mineMap.get("id") != null) {
            fromId = String.valueOf(mineMap.get("id"));
        }
        if (fromId == null) {
            fromId = FaAuth.currentUserId(request);
        }
        if (fromId == null || targetId == null || content == null) {
            return FaResult.fail("110000", "消息参数不完整");
        }

        Map<String, Object> extras = new LinkedHashMap<>();
        // 白名单必须覆盖 appfa 全部扩展键：语音时长用 voiceDuration、视频用 videoDuration，
        // 引用用 quotedMessage；漏一个就会被静默丢弃（曾导致 App 语音恒为 0"）
        for (String k : List.of("fileName", "fileSize", "duration", "videoDuration", "voiceDuration",
            "videoPoster", "latitude", "longitude", "address", "quotedMessage", "replyInfo")) {
            if (body.get(k) != null) {
                extras.put(k, body.get(k));
            }
        }
        if ("IMAGE".equals(contentType) || "FILE".equals(contentType)
            || "VOICE".equals(contentType) || "VIDEO".equals(contentType)) {
            // 旧版图片消息 content 是 img[URL] 包裹文本；URL 同时冗余进 contenturl 供消费
            String url = content;
            if (content.startsWith("img[") && content.endsWith("]")) {
                url = content.substring(4, content.length() - 1);
            }
            extras.put("contenturl", url);
        }

        // 20261027-chenweihua：引用兜底——quotedMessage/replyInfo 已在白名单透传给 FaImService 归一落库；
        // 个别旧包只带 replyCid（被引用消息ID），补一个只含锚点 id 的引用，至少保留点击定位能力。
        if (body.get("quotedMessage") == null && body.get("replyInfo") == null) {
            String replyCid = str(body.get("replyCid"));
            if (replyCid != null && !replyCid.isBlank()) {
                extras.put("quotedMessage", Map.of("id", replyCid));
            }
        }

        // 统一写入：原生 im_message + im_session，提交后同时推 PC 与 appfa 实时通道
        String msgId = imService.saveMessage(fromId, targetId, type, content, contentType, cid, extras);
        return FaResult.ok(Map.of("msgId", msgId)).message("发送成功");
    }

    /** SSE 流：GET /fa/api/im/transport/sse/stream?sessionId= —— EventSource 无法带头，握手期校验用户存在 */
    @SaIgnore
    @GetMapping(value = "/api/im/transport/sse/stream", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter sseStream(@RequestParam(required = false) String sessionId,
                                @RequestHeader(value = "Authorization", required = false) String authorization,
                                @RequestParam(value = "userAccessToken", required = false) String accessToken,
                                HttpServletRequest request) {
        // sessionId 即 userId（appfa 传的是自己ID）。握手只能凭 sessionId——与旧后台同口径，
        // 底线校验：必须是存在的用户，防任意字符串占连接位。
        if (sessionId == null || sessionId.isBlank() || !sessionId.matches("\\d{1,19}")) {
            throw new IllegalArgumentException("sessionId非法");
        }
        Long userExists = jdbcTemplate.queryForObject(
            "select count(*) from sys_user where user_id = ?::bigint and del_flag = '0'", Long.class, sessionId);
        if (userExists == null || userExists == 0) {
            throw new IllegalArgumentException("sessionId对应用户不存在");
        }
        return sseHub.connect(sessionId);
    }

    /** 普通轮询：GET /fa/api/im/transport/poll/messages?sessionId=&lastMessageId= */
    @GetMapping("/api/im/transport/poll/messages")
    public FaResult pollMessages(@RequestParam(required = false) String sessionId,
                                 @RequestParam(required = false) String lastMessageId,
                                 HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null || sessionId == null || !sessionId.equals(uid)) {
            return FaResult.fail("040000", "未登录或sessionId不一致");
        }
        return FaResult.ok(fetchUnread(uid, resolveCursorTime(lastMessageId)));
    }

    /** 长轮询：GET /fa/api/im/transport/longpoll/messages?sessionId=&lastMessageId= —— 最长挂 25s */
    @GetMapping("/api/im/transport/longpoll/messages")
    public FaResult longPollMessages(@RequestParam(required = false) String sessionId,
                                     @RequestParam(required = false) String lastMessageId,
                                     HttpServletRequest request) throws InterruptedException {
        String uid = FaAuth.currentUserId(request);
        if (uid == null || sessionId == null || !sessionId.equals(uid)) {
            return FaResult.fail("040000", "未登录或sessionId不一致");
        }
        long deadline = System.currentTimeMillis() + 25_000;
        // 游标只解析一次：挂起期间每 2s 重查，反复按主键回查游标时间是纯浪费
        java.sql.Timestamp cursorTime = resolveCursorTime(lastMessageId);
        List<Map<String, Object>> rows = fetchUnread(uid, cursorTime);
        // 无消息时挂起轮询：超时返回空数组，appfa LongPollingTransport 拿到 success:true+data:[] 会立即重发起
        while (rows.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(2000);
            rows = fetchUnread(uid, cursorTime);
        }
        return FaResult.ok(rows);
    }

    /** EMQX 健康检查：GET /fa/api/im/transport/emqx/health —— appfa 判 statusCode 200 && success===true */
    @GetMapping("/api/im/transport/emqx/health")
    public FaResult emqxHealth() {
        if (!mqttEnabled) {
            // MQTT 未启用：success=false，appfa 判 emqxAvailable=false 降级其他通道
            return FaResult.fail("110000", "EMQX未启用");
        }
        String host;
        int port;
        String protocol;
        try {
            String withoutScheme = mqttBrokerUrl.replaceFirst("^(tcp|tls|ws|wss)://", "");
            host = withoutScheme.split(":")[0];
            port = withoutScheme.contains(":") ? Integer.parseInt(withoutScheme.split(":")[1]) : 1883;
            protocol = mqttBrokerUrl.split("://")[0];
        } catch (Exception e) {
            host = "localhost";
            port = 1883;
            protocol = "tcp";
        }
        FaResult ok = FaResult.ok();
        ok.field("data", Map.of(
            "host", host, "port", port, "protocol", protocol,
            "status", "running", "enabled", true));
        return ok;
    }

    // ==================== 私有工具 ====================

    /**
     * 解析轮询游标：appfa 传的 lastMessageId 是上一次收到的**消息ID**（im_message.id，UUID）。
     * <p>返回 null 表示游标缺失或查不到（例如 App 升级前残留的会话ID、数字 0）。绝不能让
     * null 进 WHERE —— 原写法 {@code send_time > (select send_time from im_message where id = ?)}
     * 在游标非法时子查询为 NULL，整个谓词为 NULL，一条都不返，正是「另一端不立即显示」的根因。
     */
    private java.sql.Timestamp resolveCursorTime(String lastMessageId) {
        if (lastMessageId == null || lastMessageId.isBlank()) {
            return null;
        }
        List<java.sql.Timestamp> found = jdbcTemplate.query(
            "select send_time from im_message where id = ?", (rs, i) -> rs.getTimestamp(1), lastMessageId);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * 拉取未读消息（数据源：im_message）。
     * 私聊：is_read='0' 的接收消息，拉走即置已读。
     * 群聊：原生按成员维度记录未读（im_group_member.unread_count），消息级没有 is_read，
     * 因此按游标增量拉取；游标无效时不返回群消息（实时由 SSE 覆盖，避免把全部群历史当未读重放）。
     * <p>已撤回的消息照常返回但标记 withdraw：不返回的话接收方拉不到就永远不会置读，
     * 撤回前已产生的未读红点会一直挂着。
     */
    private List<Map<String, Object>> fetchUnread(String uid, java.sql.Timestamp cursorTime) {
        // 游标无效时私聊不加时间条件：is_read='0' 本身已把范围收敛在未读消息内
        List<Map<String, Object>> rows = new ArrayList<>(jdbcTemplate.query(
            "select id, from_user_id, to_user_id, chat_type, content, content_type, client_msg_id, ext_data, "
            + "withdraw_time, extract(epoch from send_time) * 1000 as ts_millis "
            + "from im_message where del_flag = '0' and chat_type = 'friend' "
            + "and to_user_id = ?::bigint and is_read = '0' "
            + (cursorTime == null ? "" : "and send_time > ? ")
            + "order by send_time asc limit 50",
            (rs, i) -> toRealtimeVO(rs.getString("id"), rs.getString("from_user_id"),
                rs.getString("to_user_id"), rs.getString("chat_type"), rs.getString("content"),
                rs.getString("content_type"), rs.getString("client_msg_id"), rs.getString("ext_data"),
                rs.getObject("ts_millis"), rs.getTimestamp("withdraw_time")),
            cursorTime == null ? new Object[]{uid} : new Object[]{uid, cursorTime}));

        // 群聊增量（仅在有有效游标时）
        if (cursorTime != null) {
            List<Map<String, Object>> groupRows = jdbcTemplate.query(
                "select id, from_user_id, to_user_id, session_id, chat_type, content, content_type, client_msg_id, ext_data, "
                + "withdraw_time, extract(epoch from send_time) * 1000 as ts_millis "
                + "from im_message where del_flag = '0' and chat_type = 'group' "
                + "and session_id in ("
                + "  select group_id from im_group_member where user_id = ?::bigint and del_flag = '0' "
                + "  union "
                + "  select group_id from im_group_user where cast(user_id as varchar) = ? and delete_type = '0') "
                + "and send_time > ? "
                + "order by send_time asc limit 50",
                (rs, i) -> toRealtimeVO(rs.getString("id"), rs.getString("from_user_id"),
                    rs.getString("session_id"), rs.getString("chat_type"), rs.getString("content"),
                    rs.getString("content_type"), rs.getString("client_msg_id"), rs.getString("ext_data"),
                    rs.getObject("ts_millis"), rs.getTimestamp("withdraw_time")),
                uid, uid, cursorTime);
            rows.addAll(groupRows);
        }

        if (rows.isEmpty()) {
            return rows;
        }
        rows.sort(Comparator.comparingLong(m -> ((Number) m.get("timestamp")).longValue()));

        // 拉走即已读：私聊逐条置读；群聊清会话与成员级未读
        for (Map<String, Object> m : rows) {
            if ("friend".equals(m.get("type"))) {
                jdbcTemplate.update(
                    "update im_message set is_read = '1', read_time = now() where id = ?", m.get("msgId"));
            } else {
                String groupId = String.valueOf(m.get("id"));
                jdbcTemplate.update(
                    "update im_group_member set unread_count = 0 "
                    + "where group_id = ? and user_id = ?::bigint and del_flag = '0'", groupId, uid);
                jdbcTemplate.update(
                    "update im_session set unread_count = 0, update_time = now() "
                    + "where owner_id = ?::varchar and group_id = ? and session_type = 'group'", uid, groupId);
            }
        }
        return rows;
    }

    /** 原生消息行 → appfa 实时报文（id/toUserId 均为会话对端：私聊=发送者，群聊=groupId）
     *  <p>字段口径与 {@code FaImController#toHistoryVO} 一致：媒体走三级兜底、时长三键同出、引用转 quotedMessage，
     *  保证「实时收到的」和「刷新后从历史读到的」长得一模一样。 */
    private Map<String, Object> toRealtimeVO(String msgId, String fromId, String toUserId, String chatType,
                                             String content, String contentTypeCode, String clientMsgId,
                                             String extDataJson, Object tsMillis,
                                             java.sql.Timestamp withdrawTime) {
        boolean group = "group".equals(chatType);
        String peerId = group ? toUserId : fromId;
        long ts = FaImService.parseTs(tsMillis);
        Map<String, Object> sender = imService.userInfo(fromId);
        Map<String, Object> ext = imService.readExtData(extDataJson);
        // 20261027-chenweihua：撤回只打标不清空原文，撤回态必须外露——否则轮询兜底拉到的撤回消息
        // 会照常渲染原文，表现为「PC 撤回了手机上还能看」。口径与 toHistoryVO 完全一致。
        boolean withdrawn = withdrawTime != null;
        String mediaUrl = withdrawn ? null : FaImService.extMediaUrl(ext, content);
        Integer duration = withdrawn ? null : FaImService.extDuration(ext);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("msgId", msgId);
        m.put("id", peerId);
        m.put("toUserId", peerId);
        m.put("groupId", group ? peerId : "");
        m.put("cid", clientMsgId != null ? clientMsgId : ext.get("cid"));
        m.put("fromId", fromId);
        m.put("fromid", fromId);
        m.put("type", group ? "group" : "friend");
        m.put("username", sender.get("name"));
        m.put("userName", sender.get("name"));
        m.put("fromName", sender.get("name"));
        m.put("avatar", sender.get("photo"));
        m.put("fromAvatar", sender.get("photo"));
        m.put("content", withdrawn ? "[撤回消息]" : content);
        m.put("contentType", withdrawn ? "withdraw" : FaImService.contentTypeText(contentTypeCode));
        m.put("timestamp", ts);
        m.put("createTime", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(ts)));
        m.put("readState", 1);
        m.put("isWithdrawn", withdrawn ? "1" : "0");
        m.put("contenturl", mediaUrl);
        m.put("fileUrl", mediaUrl);
        m.put("fileName", ext.get("fileName"));
        m.put("fileSize", ext.get("fileSize"));
        m.put("duration", duration);
        m.put("voiceDuration", duration);
        m.put("videoDuration", duration);
        m.put("videoPoster", withdrawn ? null : ext.get("videoPoster"));
        // 20261027-chenweihua：轮询/长轮询报文补引用块，与 SSE、历史三通道口径一致
        m.put("quotedMessage", withdrawn ? null : FaImService.extQuotedMessage(ext));
        m.put("latitude", withdrawn ? null : FaImService.extLat(ext));
        m.put("longitude", withdrawn ? null : FaImService.extLng(ext));
        m.put("address", withdrawn ? null : FaImService.extAddress(ext));
        return m;
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
