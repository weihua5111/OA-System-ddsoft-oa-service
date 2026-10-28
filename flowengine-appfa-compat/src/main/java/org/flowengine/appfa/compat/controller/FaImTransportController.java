package org.flowengine.appfa.compat.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaAuth;
import org.flowengine.appfa.compat.common.FaResult;
import org.flowengine.appfa.compat.service.FaImService;
import org.flowengine.appfa.compat.service.FaSseHub;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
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
     * <p>
     * 20261028-安全整改（BUG-007，审计 P0）：发送者身份强制取登录态，忽略请求体 mine.id。
     * 原实现优先取 body.mine.id，匿名攻击者伪造 mine.id 即可冒名发消息（已实测复现）；
     * mine.id 仅保留给前端展示用途，服务端身份以 Sa-Token 会话为准。
     */
    @PostMapping("/api/im/message/send")
    public FaResult send(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        String fromId = FaAuth.currentUserId(request);
        if (fromId == null) {
            return FaResult.fail("040000", "请先登录");
        }
        String type = body.get("type") == null ? "friend" : String.valueOf(body.get("type"));
        String targetId = str(body.get("id"));
        String content = str(body.get("content"));
        String contentType = body.get("contentType") == null ? "TEXT" : String.valueOf(body.get("contentType"));
        String cid = str(body.get("cid"));

        if (targetId == null || content == null) {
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

    /**
     * SSE 流：GET /fa/api/im/transport/sse/stream?sessionId= —— EventSource 无法带头，登录态经
     * userAccessToken（query）/ Authorization（header）传递，握手期校验凭证并绑定用户。
     * <p>
     * 20261028-安全整改（BUG-003，审计 P0）：原实现仅校验「sessionId 是存在的用户」，
     * 匿名者可凭任意存在的 userId 订阅其实时消息流（已实测复现）。现要求凭证为有效
     * Sa-Token 会话且会话用户必须等于 sessionId——只能订阅自己的消息流。
     * 校验范式与 RedisWebSocketHandler#revalidateSession 一致：getLoginIdByToken
     * 脱上下文校验令牌有效性，LoginHelper.getLoginUser 取会话用户。
     */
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
        String token = authorization != null && authorization.startsWith("Bearer ")
            ? authorization.substring(7).trim() : accessToken;
        String uid = resolveSseUserId(token);
        if (uid == null || !uid.equals(sessionId)) {
            throw new IllegalArgumentException("登录态无效或与sessionId不一致");
        }
        Long userExists = jdbcTemplate.queryForObject(
            "select count(*) from sys_user where user_id = ?::bigint and del_flag = '0'", Long.class, sessionId);
        if (userExists == null || userExists == 0) {
            throw new IllegalArgumentException("sessionId对应用户不存在");
        }
        return sseHub.connect(sessionId);
    }

    /** 按令牌值解析登录用户ID（脱上下文）：令牌无效/会话缓存缺失返回 null */
    private String resolveSseUserId(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            Object loginId = cn.dev33.satoken.stp.StpUtil.getLoginIdByToken(token);
            if (loginId == null) {
                return null;
            }
            LoginUser loginUser = LoginHelper.getLoginUser(token);
            return loginUser != null && loginUser.getUserId() != null
                ? String.valueOf(loginUser.getUserId()) : null;
        } catch (Exception e) {
            log.debug("[FaIm] SSE 令牌解析失败: {}", e.getMessage());
            return null;
        }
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
        return FaResult.ok(fetchUnread(uid, lastMessageId));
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
        List<Map<String, Object>> rows = fetchUnread(uid, lastMessageId);
        // 无消息时挂起轮询：超时返回空数组，appfa LongPollingTransport 拿到 success:true+data:[] 会立即重发起
        while (rows.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(2000);
            rows = fetchUnread(uid, lastMessageId);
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
     * 拉取未读消息（数据源：im_message）。
     * 私聊：is_read='0' 的接收消息，拉走即置已读。
     * 群聊：原生按成员维度记录未读（im_group_member.unread_count），消息级没有 is_read，
     * 因此按 lastMessageId 游标增量拉取；没有游标时不返回群消息（实时由 SSE 覆盖，避免把全部群历史当未读重放）。
     */
    private List<Map<String, Object>> fetchUnread(String uid, String lastMessageId) {
        List<Map<String, Object>> rows = new ArrayList<>(jdbcTemplate.query(
            "select id, from_user_id, to_user_id, chat_type, content, content_type, client_msg_id, ext_data, "
            + "extract(epoch from send_time) * 1000 as ts_millis "
            + "from im_message where del_flag = '0' and chat_type = 'friend' "
            + "and to_user_id = ?::bigint and is_read = '0' "
            + (lastMessageId != null && !lastMessageId.isBlank()
                ? "and send_time > (select send_time from im_message where id = ?) " : "")
            + "order by send_time asc limit 50",
            (rs, i) -> toRealtimeVO(rs.getString("id"), rs.getString("from_user_id"),
                rs.getString("to_user_id"), rs.getString("chat_type"), rs.getString("content"),
                rs.getString("content_type"), rs.getString("client_msg_id"), rs.getString("ext_data"),
                rs.getObject("ts_millis")),
            lastMessageId != null && !lastMessageId.isBlank()
                ? new Object[]{uid, lastMessageId} : new Object[]{uid}));

        // 群聊增量（仅在有游标时）
        if (lastMessageId != null && !lastMessageId.isBlank()) {
            List<Map<String, Object>> groupRows = jdbcTemplate.query(
                "select id, from_user_id, to_user_id, session_id, chat_type, content, content_type, client_msg_id, ext_data, "
                + "extract(epoch from send_time) * 1000 as ts_millis "
                + "from im_message where del_flag = '0' and chat_type = 'group' "
                + "and session_id in ("
                + "  select group_id from im_group_member where user_id = ?::bigint and del_flag = '0' "
                + "  union "
                + "  select group_id from im_group_user where cast(user_id as varchar) = ? and delete_type = '0') "
                + "and send_time > (select send_time from im_message where id = ?) "
                + "order by send_time asc limit 50",
                (rs, i) -> toRealtimeVO(rs.getString("id"), rs.getString("from_user_id"),
                    rs.getString("session_id"), rs.getString("chat_type"), rs.getString("content"),
                    rs.getString("content_type"), rs.getString("client_msg_id"), rs.getString("ext_data"),
                    rs.getObject("ts_millis")),
                uid, uid, lastMessageId);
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
                                             String extDataJson, Object tsMillis) {
        boolean group = "group".equals(chatType);
        String peerId = group ? toUserId : fromId;
        long ts = FaImService.parseTs(tsMillis);
        Map<String, Object> sender = imService.userInfo(fromId);
        Map<String, Object> ext = imService.readExtData(extDataJson);
        String mediaUrl = FaImService.extMediaUrl(ext, content);
        Integer duration = FaImService.extDuration(ext);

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
        m.put("content", content);
        m.put("contentType", FaImService.contentTypeText(contentTypeCode));
        m.put("timestamp", ts);
        m.put("createTime", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(ts)));
        m.put("readState", 1);
        m.put("isWithdrawn", "0");
        m.put("contenturl", mediaUrl);
        m.put("fileUrl", mediaUrl);
        m.put("fileName", ext.get("fileName"));
        m.put("fileSize", ext.get("fileSize"));
        m.put("duration", duration);
        m.put("voiceDuration", duration);
        m.put("videoDuration", duration);
        m.put("videoPoster", ext.get("videoPoster"));
        // 20261027-chenweihua：轮询/长轮询报文补引用块，与 SSE、历史三通道口径一致
        m.put("quotedMessage", FaImService.extQuotedMessage(ext));
        m.put("latitude", FaImService.extLat(ext));
        m.put("longitude", FaImService.extLng(ext));
        m.put("address", FaImService.extAddress(ext));
        return m;
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
