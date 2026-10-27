package org.flowengine.web.bridge;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.event.AppfaMessageSentEvent;
import org.flowengine.appfa.compat.service.FaImRealtimePublisher;
import org.flowengine.appfa.compat.service.FaImService;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.event.ImMessageSentEvent;
import org.flowengine.application.im.service.ImChatSessionWriter;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImPushService;
import org.flowengine.application.im.service.ImRealtimePayloadBuilder;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261027-chenweihua：PC 端（原生 IM）与移动端（appfa）IM 的跨端桥接。
 * <p>
 * 背景：两端跑在同一个 oa-service 进程里，但历史数据是两套表——
 * 原生用 im_message / im_session，appfa 用 im_msg_content / layim_users。
 * 之前两端只能各看各的历史与实时消息，等于「连同一个后台但互相看不见」。
 * <p>
 * 桥接规则（消息ID 两端保持一致，避免重复与对不齐）：
 * 1. appfa 发消息 → {@link AppfaMessageSentEvent} → 写 im_message/im_session，再推 PC 三通道；
 * 2. PC 发消息 → {@link ImMessageSentEvent} → 写 im_msg_content/layim_users，再推 appfa SSE。
 * <p>
 * 防回环：桥接只调用仓储与底层写入服务，绝不发布上述两种事件，因此不会互相触发。
 * 幂等：写入前按 msgId 判重，事件重投不会产生重复消息或重复未读。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImCrossEndBridge {

    private final ImMessageRepository messageRepository;
    private final ImChatSessionWriter chatSessionWriter;
    private final ImPushService pushService;
    private final ImRealtimePushService realtimePushService;
    private final ImGroupApplicationService groupApplicationService;
    private final FaImService faImService;
    private final FaImRealtimePublisher faRealtimePublisher;

    /**
     * 移动端 → PC：appfa 消息入库后，写入原生 im_message/im_session 并推原生实时通道。
     * 异步执行，避免拖慢移动端发送响应。
     */
    @Async("imPushExecutor")
    @EventListener
    public void onAppfaMessageSent(AppfaMessageSentEvent event) {
        String msgId = event.msgId();
        if (msgId == null || msgId.isBlank()) {
            return;
        }
        try {
            // 幂等：同一消息重复投递（MQ 重试/前端重发）直接跳过
            if (messageRepository.findById(msgId).isPresent()) {
                log.debug("[Bridge] 原生IM已存在该消息，跳过: msgId={}", msgId);
                return;
            }
            String fromId = event.fromId();
            String peerId = event.targetId();
            if (fromId == null || fromId.isBlank() || peerId == null || peerId.isBlank()) {
                return;
            }
            boolean group = "group".equals(event.type());
            String contentType = event.contentType() == null || event.contentType().isBlank()
                    ? "TEXT" : event.contentType();
            Map<String, Object> extras = event.extras() != null ? event.extras() : Map.of();

            // appfa 图片/文件消息的 content 是 img[URL] 包裹文本，原生 IM 存裸 URL + fileUrl 扩展
            String content = event.content() == null ? "" : event.content();
            String mediaUrl = resolveMediaUrl(content, extras);
            if (mediaUrl != null) {
                content = mediaUrl;
            }

            Map<String, Object> sender = faImService.userInfo(fromId);
            String sessionId = group ? peerId : buildSessionId(fromId, peerId);

            ImMessage message = new ImMessage();
            message.setId(msgId);
            message.setClientMsgId(event.cid());
            message.setSessionId(sessionId);
            message.setFromUserId(fromId);
            message.setFromUsername(str(sender.get("name")));
            message.setFromUserAvatar(str(sender.get("photo")));
            // 与原生落库口径一致：群聊也把 groupId 写进 to_user_id（历史按 session_id 查询）
            message.setToUserId(peerId);
            message.setType(group ? "group" : "friend");
            message.setContent(content);
            message.setContentType(contentTypeCode(contentType));
            message.setFileUrl(mediaUrl != null ? mediaUrl : str(extras.get("contenturl")));
            message.setFileName(str(extras.get("fileName")));
            message.setFileSize(toLong(extras.get("fileSize")));
            message.setDuration(toDuration(extras.get("videoDuration")));
            message.setCreateBy(fromId);
            message.setCreateTime(LocalDateTime.ofInstant(Instant.ofEpochMilli(
                    event.timestamp() > 0 ? event.timestamp() : System.currentTimeMillis()), ZoneOffset.ofHours(8)));
            message.setConversationSeq(messageRepository.getNextConversationSeq(sessionId));

            messageRepository.save(message);

            // 会话两侧维护（PC 端会话列表要能看到这条消息）
            Long fromUserId = toLong(fromId);
            if (fromUserId != null) {
                chatSessionWriter.writeSenderAndReceiver(fromUserId, peerId, event.type(), message);
            }

            MessageDTO dto = MessageDTO.builder()
                    .msgId(msgId)
                    .conversationSeq(message.getConversationSeq())
                    .fromId(fromId)
                    .fromUsername(message.getFromUsername())
                    .fromUserPhoto(message.getFromUserAvatar())
                    .toUserId(peerId)
                    .type(group ? "group" : "friend")
                    .content(content)
                    .contentType(contentType)
                    .fileUrl(message.getFileUrl())
                    .fileName(message.getFileName())
                    .fileSize(message.getFileSize())
                    .duration(message.getDuration())
                    .timestamp(message.getTimestamp())
                    .sendTime(message.getCreateTime())
                    .username(message.getFromUsername())
                    .avatar(message.getFromUserAvatar())
                    .build();

            if (group) {
                // 群成员取「原生成员 ∪ appfa 成员」：appfa 建的群只在 im_group_user 里
                Map<String, Object> payload = ImRealtimePayloadBuilder.build(dto, peerId);
                List<String> members = resolveAllGroupMemberIds(peerId);
                realtimePushService.pushToGroup(members, payload, fromId);
                // 发信方多端同步（PC 端同账号其它窗口也要立刻看到）
                realtimePushService.pushToUser(fromId, payload);
            } else {
                // 私聊：pushWithFallbackAsync 已包含接收方投递 + 发信方多端同步 + 离线兜底
                pushService.pushWithFallbackAsync(dto, peerId);
            }

            log.info("[Bridge] appfa→PC 同步完成: msgId={}, from={}, peer={}, group={}",
                    msgId, fromId, peerId, group);
        } catch (Exception e) {
            // 桥接失败不能影响移动端发送（消息已入库，重投时按 msgId 幂等）
            log.error("[Bridge] appfa→PC 同步失败: msgId={}, err={}", msgId, e.getMessage(), e);
        }
    }

    /**
     * PC → 移动端：原生 IM 消息提交后，写入 appfa 的 im_msg_content/layim_users，并推 appfa SSE。
     */
    @Async("imPushExecutor")
    @EventListener
    public void onImMessageSent(ImMessageSentEvent event) {
        MessageDTO dto = event.message();
        if (dto == null || dto.getMsgId() == null || dto.getMsgId().isBlank()) {
            return;
        }
        try {
            String fromId = dto.getFromId();
            String peerId = dto.getToUserId();
            if (fromId == null || fromId.isBlank() || peerId == null || peerId.isBlank()) {
                return;
            }
            boolean group = "group".equals(event.chatType());
            String type = group ? "group" : "friend";
            String contentType = dto.getContentType() == null || dto.getContentType().isBlank()
                    ? "TEXT" : dto.getContentType();

            // 媒体扩展字段按 appfa 口径写入 extra_data
            Map<String, Object> extras = new LinkedHashMap<>();
            if (dto.getFileName() != null && !dto.getFileName().isBlank()) {
                extras.put("fileName", dto.getFileName());
            }
            if (dto.getFileSize() != null) {
                extras.put("fileSize", dto.getFileSize());
            }
            if (dto.getDuration() != null && dto.getDuration() > 0) {
                extras.put("videoDuration", dto.getDuration());
            }
            String mediaUrl = null;
            if (isMedia(contentType)) {
                mediaUrl = dto.getFileUrl() != null && !dto.getFileUrl().isBlank()
                        ? dto.getFileUrl() : dto.getContent();
                if (mediaUrl != null) {
                    extras.put("contenturl", mediaUrl);
                }
            }
            String content = mediaUrl != null ? mediaUrl : dto.getContent();

            // 显式 msgId 入库：两端同一 ID，重投时内部按 msgId 判重（幂等）
            faImService.saveMessage(dto.getMsgId(), fromId, peerId, type, content, contentType,
                    dto.getMsgId(), extras);

            // 推 appfa 的 SSE/轮询通道（在线才推，离线靠 poll 兜底）
            faRealtimePublisher.publish(fromId, peerId, type, content, contentType,
                    null, dto.getMsgId(), extras, dto.getTimestamp());

            log.info("[Bridge] PC→appfa 同步完成: msgId={}, from={}, peer={}, group={}",
                    dto.getMsgId(), fromId, peerId, group);
        } catch (Exception e) {
            log.error("[Bridge] PC→appfa 同步失败: msgId={}, err={}", dto.getMsgId(), e.getMessage(), e);
        }
    }

    /** 群成员并集：原生 im_group_member + appfa im_group_user（appfa 建的群只存在于后者） */
    private List<String> resolveAllGroupMemberIds(String groupId) {
        Set<String> ids = new LinkedHashSet<>();
        try {
            List<String> nativeIds = groupApplicationService.resolveMemberIds(groupId);
            if (nativeIds != null) {
                ids.addAll(nativeIds);
            }
        } catch (Exception e) {
            log.warn("[Bridge] 查询原生群成员失败: groupId={}, err={}", groupId, e.getMessage());
        }
        try {
            ids.addAll(faImService.groupMemberIds(groupId));
        } catch (Exception e) {
            log.warn("[Bridge] 查询appfa群成员失败: groupId={}, err={}", groupId, e.getMessage());
        }
        return List.copyOf(ids);
    }

    /** 与原生 IM 会话ID生成规则一致：私聊 a_b（数字ID按数值排序，字符串按字典序），群聊即 groupId */
    private String buildSessionId(String userId, String peerId) {
        int cmp;
        if (isNumeric(userId) && isNumeric(peerId)) {
            cmp = new BigInteger(userId).compareTo(new BigInteger(peerId));
        } else {
            cmp = userId.compareTo(peerId);
        }
        return cmp <= 0 ? userId + "_" + peerId : peerId + "_" + userId;
    }

    /** 媒体消息 URL：优先 contenturl 扩展，其次 img[URL] 解包 */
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

    /** appfa contentType 文本 → 原生 im_message.content_type 数字编码 */
    private Integer contentTypeCode(String contentType) {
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

    private boolean isMedia(String contentType) {
        return "IMAGE".equalsIgnoreCase(contentType) || "FILE".equalsIgnoreCase(contentType)
                || "VOICE".equalsIgnoreCase(contentType) || "VIDEO".equalsIgnoreCase(contentType);
    }

    private boolean isNumeric(String value) {
        return value != null && value.matches("\\d+");
    }

    private Long toLong(String value) {
        if (value == null || !value.matches("\\d{1,19}")) {
            return null;
        }
        return Long.parseLong(value);
    }

    private Long toLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        return toLong(str(value));
    }

    private Integer toDuration(Object value) {
        Long v = toLong(value);
        return v == null ? null : v.intValue();
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
