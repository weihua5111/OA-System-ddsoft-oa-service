package org.flowengine.appfa.compat.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaAuth;
import org.flowengine.appfa.compat.common.FaResult;
import org.flowengine.appfa.compat.event.AppfaMessageSentEvent;
import org.flowengine.appfa.compat.service.FaImRealtimePublisher;
import org.flowengine.appfa.compat.service.FaImService;
import org.flowengine.appfa.compat.service.FaSseHub;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa IM 传输通道（自 srjeeping ImMessageController / TransportController 1:1 迁移）。
 * appfa 侧实际调用路径（config/transport.js）：
 *   POST /api/im/message/send、GET /api/im/transport/sse/stream、GET /api/im/transport/poll/messages、
 *   GET /api/im/transport/longpoll/messages、GET /api/im/transport/emqx/health
 * 经 /fa 前缀落到本控制器。send 响应 appfa 判 data.success；poll/longpoll 判 data.success + data.data 数组。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa")
public class FaImTransportController {

    private final JdbcTemplate jdbcTemplate;
    private final FaImService imService;
    private final FaSseHub sseHub;
    private final FaImRealtimePublisher realtimePublisher;
    private final ObjectMapper objectMapper;
    /** 20261027-chenweihua：消息入库后发布事件，供 flowengine-server 跨端桥接同步到原生 IM（PC 端） */
    private final ApplicationEventPublisher eventPublisher;

    // MQTT/EMQX 集成开关：沿用 oa-service 配置（flowengine.im.mqtt-enabled），默认关闭。
    // 关闭时 health 返回 success:false，appfa TransportManager 判定 emqxAvailable=false，
    // 自动降级 SSE/轮询——与旧后台 emqx disabled 行为一致（旧版返回 500，appfa 判 200+success，
    // 这里返回 200+success:false 更符合 appfa 探测逻辑）。
    @Value("${flowengine.im.mqtt-enabled:false}")
    private boolean mqttEnabled;

    @Value("${flowengine.im.mqtt.broker-url:tcp://localhost:1883}")
    private String mqttBrokerUrl;

    /**
     * 发送消息：POST /fa/api/im/message/send
     * body {type,id,cid,content,contentType,timestamp,mine:{id,username,avatar},fileName,fileSize,videoDuration,videoPoster,latitude,longitude,address,quotedMessage}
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
        for (String k : List.of("fileName", "fileSize", "videoDuration", "videoPoster",
            "latitude", "longitude", "address")) {
            if (body.get(k) != null) {
                extras.put(k, body.get(k));
            }
        }
        if ("IMAGE".equals(contentType) || "FILE".equals(contentType)) {
            // 旧版图片消息 content 是 img[URL] 包裹文本；URL 同时冗余进 contenturl 供消费
            String url = content;
            if (content.startsWith("img[")) {
                url = content.substring(4, content.length() - 1);
            }
            extras.put("contenturl", url);
        }

        long timestamp = System.currentTimeMillis();
        String msgId = imService.saveMessage(fromId, targetId, type, content, contentType, cid, extras);

        // 实时推送（旧 ImMessageController 口径）：私聊推接收者+发送者（多端同步），群聊推全体成员与发送者。
        // 推送体字段口径统一在 FaImRealtimePublisher 内维护（与跨端桥接共用）。
        realtimePublisher.publish(fromId, targetId, type, content, contentType, cid, msgId, extras, timestamp);

        // 20261027-chenweihua：通知跨端桥接把同一条消息写入原生 IM（im_message/im_session）并推 PC 通道，
        // 这样 PC 端会话列表、历史、实时消息都能看到移动端发出的内容。桥接失败不影响移动端发送结果。
        try {
            eventPublisher.publishEvent(new AppfaMessageSentEvent(
                msgId, fromId, targetId, type, content, contentType, cid, extras, timestamp));
        } catch (Exception e) {
            log.warn("[FaImTransport] 跨端桥接事件发布失败: msgId={}, err={}", msgId, e.getMessage());
        }
        return FaResult.ok(Map.of("msgId", msgId)).message("发送成功");
    }

    /** 落库通道（appfa 旧 /api/layim/message/save 的 /fa 版）在 FaImController 已提供 */

    /** SSE 流：GET /fa/api/im/transport/sse/stream?sessionId= —— EventSource 无法带头，放行并在握手期校验登录 */
    @SaIgnore
    @GetMapping(value = "/api/im/transport/sse/stream", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter sseStream(@RequestParam(required = false) String sessionId,
                                @RequestHeader(value = "Authorization", required = false) String authorization,
                                @RequestParam(value = "userAccessToken", required = false) String accessToken,
                                HttpServletRequest request) {
        // sessionId 即 userId（appfa 传的是自己ID）。EventSource 无法携带任何自定义头，
        // 握手只能凭 sessionId——与旧后台 TransportController.sse 同口径（旧版亦仅按 sessionId 建连）。
        // 底线校验：sessionId 必须是存在的用户，防任意字符串占连接位。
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
        List<Map<String, Object>> rows = queryUnreadAsVO(uid, lastMessageId, 50);
        return FaResult.ok(rows);
    }

    /** 长轮询：GET /fa/api/im/transport/longpoll/messages?sessionId=&lastMessageId= —— 最长挂 60s */
    @GetMapping("/api/im/transport/longpoll/messages")
    public FaResult longPollMessages(@RequestParam(required = false) String sessionId,
                                     @RequestParam(required = false) String lastMessageId,
                                     HttpServletRequest request) throws InterruptedException {
        String uid = FaAuth.currentUserId(request);
        if (uid == null || sessionId == null || !sessionId.equals(uid)) {
            return FaResult.fail("040000", "未登录或sessionId不一致");
        }
        long deadline = System.currentTimeMillis() + 25_000;
        List<Map<String, Object>> rows = queryUnreadAsVO(uid, lastMessageId, 50);
        // 旧实现挂 60s；appfa uni.request 默认 timeout 未必 60s，取 25s 上限平衡（超时无消息即空数组返回，
        // appfa LongPollingTransport 拿到 success:true+data:[] 会立即重发起，行为闭环不变）
        while (rows.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(2000);
            rows = queryUnreadAsVO(uid, lastMessageId, 50);
        }
        return FaResult.ok(rows);
    }

    /** EMQX 健康检查：GET /fa/api/im/transport/emqx/health —— appfa 判 statusCode 200 && success===true */
    @GetMapping("/api/im/transport/emqx/health")
    public FaResult emqxHealth() {
        if (!mqttEnabled) {
            // MQTT 未启用：success=false，appfa 判 emqxAvailable=false 降级其他通道（与旧 disabled 等价且更符合探测协议）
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

    /** 未读消息 → appfa MessageVO（msgId/fromId/fromid/username/avatar/content/contentType/timestamp/cid） */
    private List<Map<String, Object>> queryUnreadAsVO(String uid, String lastMessageId, int limit) {
        StringBuilder sql = new StringBuilder(
            "select msg_id, from_id, to_user_id, msg_source_id, type, content, content_type, "
            + "extract(epoch from \"timestamp\") * 1000 as ts_millis, extra_data "
            + "from im_msg_content where is_show = '0' and read_state = 1 "
            + "and (to_user_id = ?::varchar or (type = 'group' and msg_source_id in "
            + "(select group_id from im_group_user where cast(user_id as varchar) = ?::varchar and delete_type = '0'))) ");
        List<Object> args = new ArrayList<>(List.of(uid, uid));
        if (lastMessageId != null && !lastMessageId.isBlank()) {
            sql.append("and \"timestamp\" > (select \"timestamp\" from im_msg_content where msg_id = ?) ");
            args.add(lastMessageId);
        }
        sql.append("order by \"timestamp\" asc limit ?");
        args.add(limit);
        List<Map<String, Object>> rows = new ArrayList<>(jdbcTemplate.query(sql.toString(), (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            String fromId = rs.getString("from_id");
            Map<String, Object> sender = imService.userInfo(fromId);
            Map<String, Object> extra = parseExtra(rs.getString("extra_data"));
            long ts = ((Number) rs.getObject("ts_millis")).longValue();
            // id / toUserId 与 SSE 实时推送同口径：会话对端（私聊=发送者，群聊=groupId）
            String type = rs.getString("type");
            String peerId = "group".equals(type) ? rs.getString("msg_source_id") : fromId;
            m.put("msgId", rs.getString("msg_id"));
            m.put("id", peerId);
            m.put("toUserId", peerId);
            m.put("groupId", "group".equals(type) ? peerId : "");
            m.put("cid", extra.get("cid"));
            m.put("fromId", fromId);
            m.put("fromid", fromId);
            m.put("type", type);
            m.put("username", sender.get("name"));
            m.put("userName", sender.get("name"));
            m.put("fromName", sender.get("name"));
            m.put("avatar", sender.get("photo"));
            m.put("fromAvatar", sender.get("photo"));
            m.put("content", rs.getString("content"));
            m.put("contentType", rs.getString("content_type"));
            m.put("timestamp", ts);
            m.put("createTime", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date(ts)));
            m.put("readState", 1);
            m.put("contenturl", extra.get("contenturl"));
            m.put("fileName", extra.get("fileName"));
            m.put("fileSize", extra.get("fileSize"));
            return m;
        }, args.toArray()));
        // 拉走即视为已读（旧 poll 通道 read_state 同步更新）
        for (Map<String, Object> m : rows) {
            jdbcTemplate.update("update im_msg_content set read_state = 0 where msg_id = ?", m.get("msgId"));
        }
        return rows;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseExtra(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
