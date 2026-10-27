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
        message.setDuration(toDuration(safeExtras.get("videoDuration")));
        message.setExtendData(buildExtendData(cid, safeExtras));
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
            MessageDTO dto = MessageDTO.builder()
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
            realtimePublisher.publish(fromId, peerId, chatType, content, contentType,
                cid, msgId, extras, timestamp);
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

    // ==================== 私有工具 ====================

    /** 媒体消息 URL：优先 contenturl 扩展，其次 img[URL] 解包；非媒体返回 null */
    private String resolveMediaUrl(String content, Map<String, Object> extras) {
        Object url = extras.get("contenturl");
        if (url != null && !String.valueOf(url).isBlank()) {
            return String.valueOf(url);
        }
        if (content != null && content.startsWith("img[") && content.endsWith("]")) {
            return content.substring(4, content.length() - 1);
        }
        return null;
    }

    /** 落扩展字段：cid 之外的业务扩展（文件信息/时长/经纬度）原样保留 */
    private String buildExtendData(String cid, Map<String, Object> extras) {
        Map<String, Object> ext = new LinkedHashMap<>();
        if (cid != null && !cid.isBlank()) {
            ext.put("cid", cid);
        }
        for (String key : List.of("fileName", "fileSize", "videoDuration", "videoPoster",
            "latitude", "longitude", "address", "contenturl")) {
            Object v = extras.get(key);
            if (v != null) {
                ext.put(key, v);
            }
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
