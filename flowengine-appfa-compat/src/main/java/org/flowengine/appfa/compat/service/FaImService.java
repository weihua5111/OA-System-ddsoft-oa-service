package org.flowengine.appfa.compat.service;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.service.ImChatSessionWriter;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImPushService;
import org.flowengine.application.im.service.ImRealtimePayloadBuilder;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 20261027-chenweihua：appfa 移动端 IM 的统一写入层。
 * <p>
 * <b>数据模型统一</b>：appfa 与 PC 端共用原生表 im_message / im_session / im_group_member，
 * 不再写旧的 im_msg_content / layim_users。发一条消息只落一次库、只维护一次会话，
 * PC 与移动端读到的历史天然一致，不需要跨端桥接、双写与事件回环。
 * <p>
 * <b>报文口径不变</b>：对外仍用 appfa 旧后台的报文（type=friend/group、contentType=IMAGE/FILE 文本、
 * cid 等），只在读写边界做「旧报文 ↔ 原生表」的映射，移动端前端零改动。
 * <p>
 * <b>群成员兼容</b>：新群成员写 im_group_member；历史 appfa 群成员只存在于 im_group_user，
 * 因此读取与推送按「原生表优先，为空回落旧表」的并集处理，保证两种来源的群都能收到消息。
 */
@Slf4j
@Service
public class FaImService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    /** 原生 IM 消息仓储（im_message） */
    private final ImMessageRepository messageRepository;
    /** 原生 IM 会话写入器（im_session 双方会话 + 群成员未读） */
    private final ImChatSessionWriter chatSessionWriter;
    /** 原生 IM 推送（PC 端三通道） */
    private final ImPushService pushService;
    private final ImRealtimePushService realtimePushService;
    private final ImGroupApplicationService groupApplicationService;
    /** appfa SSE 推送；与 FaImRealtimePublisher 互相依赖（它要用本类的 userInfo/群成员），故 Lazy 打断循环 */
    private final FaImRealtimePublisher realtimePublisher;

    @Autowired
    public FaImService(JdbcTemplate jdbcTemplate,
                       ObjectMapper objectMapper,
                       ImMessageRepository messageRepository,
                       ImChatSessionWriter chatSessionWriter,
                       ImPushService pushService,
                       ImRealtimePushService realtimePushService,
                       ImGroupApplicationService groupApplicationService,
                       @Lazy FaImRealtimePublisher realtimePublisher) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.messageRepository = messageRepository;
        this.chatSessionWriter = chatSessionWriter;
        this.pushService = pushService;
        this.realtimePushService = realtimePushService;
        this.groupApplicationService = groupApplicationService;
        this.realtimePublisher = realtimePublisher;
    }

    /**
     * appfa 发送消息（唯一写入口）：落原生 im_message → 维护 im_session → 事务提交后双端实时推送。
     *
     * @param fromId        发送者 userId（数字字符串）
     * @param toIdOrGroupId 私聊=对端 userId；群聊=groupId
     * @param type          friend / group
     * @param content       原始 content（图片/文件可能是 img[URL] 包装文本）
     * @param contentType   IMAGE/FILE/VOICE/VIDEO/TEXT...
     * @param cid           客户端消息ID（幂等键，落 client_msg_id）
     * @param extras        fileName/fileSize/videoDuration/contenturl/经纬度等扩展
     * @return 消息ID
     */
    @Transactional(rollbackFor = Exception.class)
    public String saveMessage(String fromId, String toIdOrGroupId, String type,
                              String content, String contentType, String cid,
                              Map<String, Object> extras) {
        boolean group = "group".equals(type);
        String chatType = group ? "group" : "friend";

        // 幂等：cid 即原生 client_msg_id，前端重发/重试不会产生两条消息
        if (cid != null && !cid.isBlank()) {
            Optional<ImMessage> existing = messageRepository.findByClientMsgId(cid);
            if (existing.isPresent()) {
                log.debug("[FaIm] cid已存在，幂等返回: cid={}, msgId={}", cid, existing.get().getId());
                return existing.get().getId();
            }
        }

        Map<String, Object> safeExtras = extras != null ? extras : Map.of();
        Map<String, Object> sender = userInfo(fromId);
        // 媒体消息：原生 content 存裸 URL，扩展里保留 contenturl 供 appfa 消费
        String mediaUrl = resolveMediaUrl(content, safeExtras);
        String persistedContent = mediaUrl != null ? mediaUrl : (content == null ? "" : content);
        String msgId = IdUtil.fastSimpleUUID();
        String sessionId = group ? toIdOrGroupId : buildSessionId(fromId, toIdOrGroupId);

        ImMessage message = new ImMessage();
        message.setId(msgId);
        message.setClientMsgId(cid);
        message.setSessionId(sessionId);
        message.setFromUserId(fromId);
        message.setFromUsername(str(sender.get("name")));
        message.setFromUserAvatar(str(sender.get("photo")));
        // 与原生落库口径一致：群聊也把 groupId 写进 to_user_id（历史按 session_id 查询）
        message.setToUserId(toIdOrGroupId);
        message.setType(chatType);
        message.setContent(persistedContent);
        message.setContentType(contentTypeCode(contentType));
        message.setFileUrl(mediaUrl != null ? mediaUrl : str(safeExtras.get("contenturl")));
        message.setFileName(str(safeExtras.get("fileName")));
        message.setFileSize(toLong(safeExtras.get("fileSize")));
        // 时长三键兼容：PC 用 duration、App 语音用 voiceDuration、App 视频用 videoDuration
        message.setDuration(toDuration(firstNonNull(
            safeExtras.get("duration"), safeExtras.get("videoDuration"), safeExtras.get("voiceDuration"))));
        // 20261027-chenweihua：引用回复归一为原生 replyInfo 口径，同时落 quote_id/quote_content 持久列，
        // 与 PC 原生发送链路的数据结构完全一致（历史接口 replyMsgId/replyContent 取自这两列）。
        Map<String, Object> replyInfo = normalizeReplyInfo(safeExtras);
        if (replyInfo != null) {
            message.setQuoteId(str(replyInfo.get("msgId")));
            message.setQuoteContent(str(replyInfo.get("content")));
        }
        message.setExtendData(buildExtendData(cid, safeExtras, replyInfo));
        message.setCreateBy(fromId);
        message.setCreateTime(LocalDateTime.now());
        message.setConversationSeq(messageRepository.getNextConversationSeq(sessionId));

        messageRepository.save(message);

        // 会话维护：发送方 + 私聊接收方（未读+1）；群成员未读异步批量补
        Long fromUserId = toLong(fromId);
        if (fromUserId != null) {
            chatSessionWriter.writeSenderAndReceiver(fromUserId, toIdOrGroupId, chatType, message);
            if (group) {
                chatSessionWriter.touchGroupMembersAsync(toIdOrGroupId, fromId, message);
            }
        }

        // 推送必须在事务提交后：否则接收方可能查到还没提交的消息
        final String fMsgId = msgId;
        final String fPeerId = toIdOrGroupId;
        final String fContent = persistedContent;
        final long timestamp = System.currentTimeMillis();
        afterCommit(() -> pushToBothEnds(fMsgId, fromId, fPeerId, chatType, fContent,
            contentType, cid, safeExtras, timestamp, message, sender));
        return msgId;
    }

    /**
     * 双端实时推送：PC 原生通道（ImPushService/WS）+ appfa SSE。
     * 两端共用同一 msgId，重复推送由前端按 msgId 去重。
     */
    private void pushToBothEnds(String msgId, String fromId, String peerId, String chatType,
                                String content, String contentType, String cid,
                                Map<String, Object> extras, long timestamp,
                                ImMessage message, Map<String, Object> sender) {
        try {
            boolean group = "group".equals(chatType);
            // 20261027-chenweihua：引用信息随 DTO 透传——PC 实时推送体（ImRealtimePayloadBuilder）
            // 与 appfa SSE 都要带上，否则接收端实时消息没有引用块、刷新后才有。
            Map<String, Object> ext = readExtData(message.getExtendData());
            Object rawReplyInfo = ext.get("replyInfo");
            MessageDTO dto = MessageDTO.builder()
                .replyMsgId(message.getQuoteId())
                .replyContent(message.getQuoteContent())
                .replyInfo(rawReplyInfo)
                .msgId(msgId)
                .conversationSeq(message.getConversationSeq())
                .fromId(fromId)
                .fromUsername(str(sender.get("name")))
                .fromUserPhoto(str(sender.get("photo")))
                .toUserId(peerId)
                .type(chatType)
                .content(content)
                .contentType(contentType)
                .fileUrl(message.getFileUrl())
                .fileName(message.getFileName())
                .fileSize(message.getFileSize())
                .duration(message.getDuration())
                .timestamp(timestamp)
                .sendTime(message.getCreateTime())
                .username(str(sender.get("name")))
                .avatar(str(sender.get("photo")))
                .build();

            if (group) {
                // PC 群推送：payload 的 id/toUserId 为群ID，成员取两表并集
                Map<String, Object> payload = ImRealtimePayloadBuilder.build(dto, peerId);
                realtimePushService.pushToGroup(groupMemberIds(peerId), payload, fromId);
                realtimePushService.pushToUser(fromId, payload);
            } else {
                // 私聊：接收方投递 + 发信方多端同步 + 离线兜底
                pushService.pushWithFallbackAsync(dto, peerId);
            }

            // appfa 通道（SSE 在线即推，离线靠 poll/longpoll 兜底）
            // 推送体的 quotedMessage 用摘要化后的版本（聊天记录只留标题），与轮询/历史口径一致
            Map<String, Object> pubExtras = extras;
            Map<String, Object> quoted = toQuotedMessage(rawReplyInfo);
            if (quoted != null) {
                pubExtras = new LinkedHashMap<>(extras);
                pubExtras.put("quotedMessage", quoted);
            }
            realtimePublisher.publish(fromId, peerId, chatType, content, contentType,
                cid, msgId, pubExtras, timestamp);
        } catch (Exception e) {
            // 推送失败不影响已入库的消息（移动端有轮询兜底，PC 有离线补拉）
            log.warn("[FaIm] 双端实时推送失败: msgId={}, err={}", msgId, e.getMessage());
        }
    }

    /**
     * 群成员ID（并集）：原生 im_group_member 为主，旧 appfa 表 im_group_user 兜底补充。
     * 新群成员只写原生表；历史 appfa 群只有旧表数据，并集保证两种群都能广播到人。
     */
    public List<String> groupMemberIds(String groupId) {
        Set<String> ids = new LinkedHashSet<>();
        try {
            List<String> nativeIds = groupApplicationService.resolveMemberIds(groupId);
            if (nativeIds != null) {
                ids.addAll(nativeIds);
            }
        } catch (Exception e) {
            log.warn("[FaIm] 读取原生群成员失败: groupId={}, err={}", groupId, e.getMessage());
        }
        try {
            List<String> legacyIds = jdbcTemplate.queryForList(
                "select cast(user_id as varchar) from im_group_user where group_id = ? and delete_type = '0'",
                String.class, groupId);
            ids.addAll(legacyIds);
        } catch (Exception e) {
            log.warn("[FaIm] 读取旧群成员失败: groupId={}, err={}", groupId, e.getMessage());
        }
        return new ArrayList<>(ids);
    }

    /** 用户概要（id→name/photo），photo 走 fa_user_profile 优先，回落 avatar oss url。
     *  LinkedHashMap 承接：头像/昵称为 null 时 Map.of 会直接 NPE（大量用户没头像） */
    public Map<String, Object> userInfo(String userId) {
        if (userId == null || !userId.matches("\\d{1,19}")) {
            return Map.of();
        }
        Map<String, Object> m = jdbcTemplate.query(
            "select cast(u.user_id as varchar) as id, u.nick_name as name, "
            + "coalesce(p.photo, o.url) as photo "
            + "from sys_user u "
            + "left join fa_user_profile p on p.user_id = u.user_id::varchar "
            + "left join sys_oss o on o.oss_id = u.avatar "
            + "where u.user_id = ?::bigint and u.del_flag = '0'",
            rs -> rs.next() ? row(rs) : null,
            userId);
        return m == null ? Map.of() : m;
    }

    // ==================== 报文 ↔ 原生表映射工具（控制器读取侧共用） ====================

    /** 原生 im_message.content_type 数字编码 → appfa 旧报文文本（前端按文本分支渲染） */
    public static String contentTypeText(String code) {
        if (code == null || code.isBlank()) {
            return "TEXT";
        }
        return switch (code.trim()) {
            case "1" -> "IMAGE";
            case "2" -> "FILE";
            case "3" -> "VOICE";
            case "4" -> "VIDEO";
            case "5" -> "MERGE_FORWARD";
            case "6" -> "LOCATION";
            default -> "TEXT";
        };
    }

    /** appfa contentType 文本 → 原生 im_message.content_type 数字编码 */
    public static Integer contentTypeCode(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return 0;
        }
        return switch (contentType.toUpperCase()) {
            case "IMAGE" -> 1;
            case "FILE" -> 2;
            case "VOICE" -> 3;
            case "VIDEO" -> 4;
            case "MERGE_FORWARD" -> 5;
            case "LOCATION" -> 6;
            default -> 0;
        };
    }

    /** 会话ID：与原生 IM 完全一致——私聊 a_b（数字按数值排序），群聊即 groupId */
    public static String buildSessionId(String userId, String peerId) {
        if (userId == null || peerId == null) {
            return userId + "_" + peerId;
        }
        int cmp;
        if (isNumeric(userId) && isNumeric(peerId)) {
            cmp = new BigInteger(userId).compareTo(new BigInteger(peerId));
        } else {
            cmp = userId.compareTo(peerId);
        }
        return cmp <= 0 ? userId + "_" + peerId : peerId + "_" + userId;
    }

    /** 消息时间戳（毫秒），SQL 里用 extract(epoch from send_time)*1000 输出 */
    public static long parseTs(Object millis) {
        return millis instanceof Number n ? n.longValue() : 0L;
    }

    /** ext_data JSON 平铺：appfa 旧报文用 contenturl/fileName/fileSize，原生表存 fileUrl/duration */
    public Map<String, Object> readExtData(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> m = objectMapper.readValue(json, Map.class);
            return m == null ? Map.of() : m;
        } catch (Exception e) {
            return Map.of();
        }
    }

    // ==================== 读取侧 ext_data 归一（历史/实时两个 VO 共用，杜绝键名漂移） ====================

    /**
     * 媒体 URL 三级兜底：原生 {@code fileUrl} →兼容层 {@code contenturl} → {@code content} 解包。
     * App 自己发的消息只写了 contenturl、PC 发的写的是 fileUrl，任一端都必须能取到，否则裂图/文件打不开。
     */
    public static String extMediaUrl(Map<String, Object> ext, String content) {
        Object url = firstNonNull(ext.get("fileUrl"), ext.get("contenturl"));
        if (url != null && !String.valueOf(url).isBlank()) {
            return String.valueOf(url);
        }
        return unwrapMedia(content);
    }

    /**
     * 时长三键兜底：{@code duration}（PC/原生列）→ {@code videoDuration}（App 视频）→ {@code voiceDuration}（App 语音）。
     * 返回 null 表示无时长信息，由前端按 0 处理。
     */
    public static Integer extDuration(Map<String, Object> ext) {
        Object v = firstNonNull(ext.get("duration"), ext.get("videoDuration"), ext.get("voiceDuration"));
        Long parsed = toLong(v);
        return parsed == null ? null : parsed.intValue();
    }

    /**
     * 引用信息 → appfa 消费口径 {@code quotedMessage}（id/fromName/content/contentType）。
     * PC 写的是 replyInfo（msgId/username），故此处做一次键名映射，无引用返回 null。
     */
    public static Map<String, Object> extQuotedMessage(Map<String, Object> ext) {
        return toQuotedMessage(ext.get("replyInfo"));
    }

    /** replyInfo（Map 或 null）→ appfa quotedMessage；聊天记录被引用时 content 只留标题摘要 */
    public static Map<String, Object> toQuotedMessage(Object raw) {
        if (!(raw instanceof Map<?, ?> map) || map.isEmpty()) {
            return null;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> info = (Map<String, Object>) map;
        Object msgId = firstNonNull(info.get("msgId"), info.get("messageId"), info.get("cid"));
        Object content = info.get("content");
        if (msgId == null && content == null) {
            return null;
        }
        Object contentType = firstNonNull(info.get("contentType"), "TEXT");
        Map<String, Object> quoted = new LinkedHashMap<>();
        quoted.put("id", msgId == null ? "" : String.valueOf(msgId));
        quoted.put("content", digestQuotedContent(contentType, content));
        quoted.put("contentType", contentType);
        quoted.put("fromName", firstNonNull(info.get("username"), info.get("fromName"), ""));
        return quoted;
    }

    /**
     * 20261027-chenweihua：被引用的「多选转发」聊天记录 content 是合并转发大 JSON
     * （{@code [MERGE_FORWARD]{...}} 或 {@code {"title":...}}），引用块直出整段报文会显示错乱，
     * 这里只取标题做摘要；contentType 可能在旧数据里丢失（写死 TEXT），故同时按内容特征兜底识别。
     */
    public static String digestQuotedContent(Object contentType, Object content) {
        String text = content == null ? "" : String.valueOf(content).trim();
        String type = contentType == null ? "TEXT" : String.valueOf(contentType).toUpperCase();
        boolean merge = "MERGE_FORWARD".equals(type) || "5".equals(type)
            || text.startsWith("[MERGE_FORWARD]") || text.startsWith("{\"title\":");
        if (!merge) {
            return text;
        }
        String json = text.startsWith("[MERGE_FORWARD]") ? text.substring("[MERGE_FORWARD]".length()).trim() : text;
        java.util.regex.Matcher m = MERGE_TITLE_PATTERN.matcher(json);
        return m.find() ? m.group(1) : "[聊天记录]";
    }

    /** 合并转发 JSON 中的标题（title 字段总是最先序列化，正则取值免去为摘要引入 JSON 解析开销） */
    private static final java.util.regex.Pattern MERGE_TITLE_PATTERN =
        java.util.regex.Pattern.compile("\"title\"\\s*:\\s*\"([^\"]+)\"");

    /** 经纬度兜底：原生写 lat/lng，兼容层写 latitude/longitude */
    public static Object extLat(Map<String, Object> ext) {
        return firstNonNull(ext.get("latitude"), ext.get("lat"));
    }

    public static Object extLng(Map<String, Object> ext) {
        return firstNonNull(ext.get("longitude"), ext.get("lng"));
    }

    public static Object extAddress(Map<String, Object> ext) {
        return firstNonNull(ext.get("address"), ext.get("locationName"));
    }

    /** 取第一个非 null 值 */
    public static Object firstNonNull(Object... values) {
        for (Object v : values) {
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    // ==================== 私有工具 ====================

    /** 媒体消息 URL：优先 contenturl 扩展，其次 img[URL] 解包；非媒体返回 null */
    private String resolveMediaUrl(String content, Map<String, Object> extras) {
        Object url = extras.get("contenturl");
        if (url != null && !String.valueOf(url).isBlank()) {
            return String.valueOf(url);
        }
        return unwrapMedia(content);
    }

    /** {@code img[URL]} 包装文本解包为裸 URL；非包装格式原样返回 */
    private static String unwrapMedia(String content) {
        if (content != null && content.startsWith("img[") && content.endsWith("]")) {
            return content.substring(4, content.length() - 1);
        }
        return null;
    }

    /** 落扩展字段：cid 之外的业务扩展（文件信息/时长/经纬度/引用）原样保留。
     *  引用统一成原生口径的 replyInfo（PC 写读同键），App 的 quotedMessage 在此转换，两端历史互相可见。
     *  replyInfo 由调用方归一一次后传入（同一份数据还要写 quote_id/quote_content，不重复解析）。 */
    private String buildExtendData(String cid, Map<String, Object> extras, Map<String, Object> replyInfo) {
        Map<String, Object> ext = new LinkedHashMap<>();
        if (cid != null && !cid.isBlank()) {
            ext.put("cid", cid);
        }
        for (String key : List.of("fileName", "fileSize", "duration", "videoDuration", "voiceDuration",
            "videoPoster", "latitude", "longitude", "address", "contenturl")) {
            Object v = extras.get(key);
            if (v != null) {
                ext.put(key, v);
            }
        }
        if (replyInfo != null) {
            ext.put("replyInfo", replyInfo);
        }
        if (ext.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(ext);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 引用信息归一为原生口径 {@code {msgId, content, contentType, username}}。
     * 兼容两种入参：PC 直接给 replyInfo；App 给 quotedMessage（键名 id/fromName）。
     * 二者都缺则返回 null（普通消息不写该键）。
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> normalizeReplyInfo(Map<String, Object> extras) {
        Object raw = firstNonNull(extras.get("replyInfo"), extras.get("quotedMessage"));
        if (!(raw instanceof Map<?, ?> map) || map.isEmpty()) {
            return null;
        }
        Map<String, Object> src = (Map<String, Object>) map;
        Object msgId = firstNonNull(src.get("msgId"), src.get("messageId"), src.get("id"), src.get("cid"));
        Object content = src.get("content");
        if (msgId == null && content == null) {
            return null;
        }
        Map<String, Object> info = new LinkedHashMap<>();
        if (msgId != null) {
            info.put("msgId", String.valueOf(msgId));
        }
        info.put("content", content == null ? "" : String.valueOf(content));
        info.put("contentType", firstNonNull(src.get("contentType"), "TEXT"));
        Object name = firstNonNull(src.get("username"), src.get("fromName"), src.get("userName"));
        if (name != null) {
            info.put("username", String.valueOf(name));
        }
        return info;
    }

    /** 事务提交后执行；无事务时直接执行 */
    private void afterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    private static Map<String, Object> row(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", rs.getString("id"));
        m.put("name", rs.getString("name"));
        m.put("photo", rs.getString("photo"));
        return m;
    }

    private static boolean isNumeric(String value) {
        return value != null && value.matches("\\d+");
    }

    private static Long toLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        String s = str(value);
        return s != null && s.matches("\\d{1,19}") ? Long.parseLong(s) : null;
    }

    private static Integer toDuration(Object value) {
        Long v = toLong(value);
        return v == null ? null : v.intValue();
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
