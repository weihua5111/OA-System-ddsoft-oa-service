package org.flowengine.application.im.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImOfflineQueueService;
import org.flowengine.application.im.service.ImPushService;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.flowengine.infrastructure.im.service.ImStreamProducerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.lang.Nullable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * IM消息推送服务实现
 * <p>
 * 20260911-修复：{@code pushWithFallback} 统一走 {@link ImRealtimePushService}
 * （WebSocket + SSE + Polling），修复「HTTP 发信、WS 在线收不到」；失败再写离线队列。
 * <p>
 * 20260912：离线仅写 {@link ImOfflineQueueService}（Redis List）。
 *
 * @author FlowEngine
 * @date 2026-08-07
 */
@Slf4j
@Service
public class ImPushServiceImpl implements ImPushService {

    @Nullable
    private final ImStreamProducerService streamProducerService;
    private final ImOfflineQueueService offlineQueueService;
    private final ImRealtimePushService realtimePushService;
    private final ImGroupApplicationService groupApplicationService;

    private static final long OFFLINE_TTL_SECONDS = 7L * 24 * 60 * 60;

    @Autowired
    public ImPushServiceImpl(
            @Nullable ImStreamProducerService streamProducerService,
            ImOfflineQueueService offlineQueueService,
            ImRealtimePushService realtimePushService,
            @Lazy ImGroupApplicationService groupApplicationService) {
        this.streamProducerService = streamProducerService;
        this.offlineQueueService = offlineQueueService;
        this.realtimePushService = realtimePushService;
        this.groupApplicationService = groupApplicationService;
    }

    @Override
    @Async("imPushExecutor")
    public void pushToWebSocketAsync(MessageDTO message) {
        // 20260911：与 pushWithFallback 对齐，走三通道门面（方法名历史遗留）
        pushWithFallback(message, message.getToUserId());
    }

    @Override
    @Async("imPushExecutor")
    public void pushWithFallbackAsync(MessageDTO message, String toUserId) {
        pushWithFallback(message, toUserId);
    }

    @Override
    public void pushWithFallback(MessageDTO message, String toUserId) {
        long startTime = System.currentTimeMillis();
        if (message == null || toUserId == null || toUserId.isBlank()) {
            log.warn("[Push] pushWithFallback 跳过：message/toUserId 为空");
            return;
        }

        // 可选：仍写 Stream（Redis 5+），与实时推送并行，不作为送达判定
        if (streamProducerService != null) {
            try {
                streamProducerService.pushMessage(toUserId, message.getMsgId(), message.getContent());
            } catch (Exception e) {
                log.warn("[Push] Stream推送失败（不影响实时通道）: toUserId={}, msgId={}, err={}",
                        toUserId, message.getMsgId(), e.getMessage());
            }
        }

        Map<String, Object> payload = buildRealtimePayload(message, toUserId);
        String type = message.getType();
        boolean group = "group".equalsIgnoreCase(type) || "GROUP".equalsIgnoreCase(type)
                || "groupchat".equalsIgnoreCase(type);

        if (group) {
            fanOutGroupMessage(message, toUserId, payload, startTime);
        } else {
            boolean delivered;
            try {
                delivered = realtimePushService.pushToUser(toUserId, payload);
            } catch (Exception e) {
                // P2-16: 线程池拒绝时触发离线兜底
                log.warn("[Push] 实时投递异常，触发离线兜底: toUserId={}, msgId={}, err={}", 
                    toUserId, message.getMsgId(), e.getMessage());
                delivered = false;
            }
            log.info("[Push] 私聊实时投递: toUserId={}, msgId={}, delivered={}, cost={}ms",
                    toUserId, message.getMsgId(), delivered, System.currentTimeMillis() - startTime);
            if (!delivered) {
                fallbackToOffline(message);
            }

            // 20260911：同账号多端同步——发信方其它浏览器/Tab 也要立刻看到自己发出的消息。
            String fromId = message.getFromId();
            if (fromId != null && !fromId.isBlank() && !fromId.equals(toUserId)) {
                Map<String, Object> senderPayload = buildRealtimePayload(message, toUserId);
                boolean senderDelivered;
                try {
                    senderDelivered = realtimePushService.pushToUser(fromId, senderPayload);
                } catch (Exception e) {
                    log.warn("[Push] 发信方多端同步异常: fromId={}, msgId={}, err={}", 
                        fromId, message.getMsgId(), e.getMessage());
                    senderDelivered = false;
                }
                log.info("[Push] 发信方多端同步: fromId={}, msgId={}, delivered={}",
                        fromId, message.getMsgId(), senderDelivered);
            }
        }
    }

    /**
     * 群聊 fan-out：查成员 → 有界并行实时投递 → 未达成员写离线 → 发信方多端同步。
     */
    private void fanOutGroupMessage(MessageDTO message, String groupId,
                                    Map<String, Object> payload, long startTime) {
        List<String> memberIds = resolveGroupMemberIds(groupId);
        String exclude = message.getFromId();
        if (memberIds.isEmpty()) {
            log.warn("[Push] 群成员为空，无法实时投递: groupId={}, msgId={}",
                    groupId, message.getMsgId());
        } else {
            ImRealtimePushService.GroupPushResult result;
            try {
                result = realtimePushService.pushToGroupDetailed(memberIds, payload, exclude);
            } catch (Exception e) {
                // P2-16: 线程池拒绝时触发离线兜底
                log.warn("[Push] 群消息实时投递异常，全部触发离线兜底: groupId={}, msgId={}, err={}", 
                    groupId, message.getMsgId(), e.getMessage());
                result = new ImRealtimePushService.GroupPushResult(0, memberIds);
            }
            int offlineWritten = 0;
            for (String offlineId : result.offlineUserIds()) {
                fallbackToOffline(copyForOffline(message, offlineId));
                offlineWritten++;
            }
            log.info("[Push] 群消息 fan-out 完成: groupId={}, msgId={}, members={}, online={}, offline={}, cost={}ms",
                    groupId, message.getMsgId(), memberIds.size(),
                    result.delivered(), offlineWritten,
                    System.currentTimeMillis() - startTime);
        }
        // 发信方多端同步（群成员循环已排除自己）
        String fromId = message.getFromId();
        if (fromId != null && !fromId.isBlank()) {
            Map<String, Object> senderPayload = buildRealtimePayload(message, groupId);
            boolean senderDelivered;
            try {
                senderDelivered = realtimePushService.pushToUser(fromId, senderPayload);
            } catch (Exception e) {
                log.warn("[Push] 群发信方多端同步异常: fromId={}, groupId={}, msgId={}, err={}", 
                    fromId, groupId, message.getMsgId(), e.getMessage());
                senderDelivered = false;
            }
            log.info("[Push] 群发信方多端同步: fromId={}, groupId={}, msgId={}, delivered={}",
                    fromId, groupId, message.getMsgId(), senderDelivered);
        }
    }

    private MessageDTO copyForOffline(MessageDTO source, String toUserId) {
        MessageDTO copy = new MessageDTO();
        copy.setMsgId(source.getMsgId());
        copy.setFromId(source.getFromId());
        copy.setFromUsername(source.getFromUsername());
        copy.setFromUserPhoto(source.getFromUserPhoto());
        copy.setToUserId(toUserId);
        copy.setType(source.getType());
        copy.setContent(source.getContent());
        copy.setContentType(source.getContentType());
        copy.setTimestamp(source.getTimestamp());
        copy.setSendTime(source.getSendTime());
        copy.setUsername(source.getUsername());
        copy.setAvatar(source.getAvatar());
        copy.setFileUrl(source.getFileUrl());
        copy.setUrl(source.getUrl());
        copy.setFileName(source.getFileName());
        copy.setFileSize(source.getFileSize());
        copy.setDuration(source.getDuration());
        return copy;
    }

    /** 与 ImWebSocketHandler / 离线补发字段对齐，前端可复用同一渲染链路。 */
    private Map<String, Object> buildRealtimePayload(MessageDTO message, String toUserId) {
        String fromId = message.getFromId() != null ? message.getFromId() : "";
        String username = message.getFromUsername() != null ? message.getFromUsername()
                : (message.getUsername() != null ? message.getUsername() : "用户" + fromId);
        String avatar = message.getFromUserPhoto() != null ? message.getFromUserPhoto()
                : (message.getAvatar() != null ? message.getAvatar() : "");
        String content = message.getContent() != null ? message.getContent() : "";
        String contentType = message.getContentType() != null ? message.getContentType() : "TEXT";
        String msgId = message.getMsgId() != null ? message.getMsgId() : "";
        long timestamp;
        if (message.getSendTime() != null) {
            timestamp = message.getSendTime().toInstant(java.time.ZoneOffset.ofHours(8)).toEpochMilli();
        } else if (message.getTimestamp() != null) {
            timestamp = message.getTimestamp();
        } else {
            timestamp = System.currentTimeMillis();
        }

        String type = message.getType();
        boolean group = "group".equalsIgnoreCase(type) || "GROUP".equalsIgnoreCase(type)
                || "groupchat".equalsIgnoreCase(type);

        // 会话对端：单聊用消息真实 toUserId（聊天对象），群聊用 groupId。
        // 注意：push 目标可能是发信方自己（多端同步），此时 toUserId 参数≠会话对端，
        // 前端 mine=true 时靠 payload.toUserId / id 定位会话，必须写会话对端而非推送目标。
        String conversationPeer;
        String dtoTo = message.getToUserId();
        if (group) {
            conversationPeer = toUserId;
        } else if (dtoTo != null && !dtoTo.isBlank()) {
            conversationPeer = dtoTo;
        } else {
            conversationPeer = toUserId;
        }

        // 结构化实时协议：仅 camelCase（fromId/msgId）；duration 可选故用可变 Map
        java.util.LinkedHashMap<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("type", group ? "group" : "friend");
        payload.put("id", conversationPeer);
        payload.put("groupId", group ? conversationPeer : "");
        payload.put("toUserId", conversationPeer);
        payload.put("msgId", msgId);
        payload.put("fromId", fromId);
        payload.put("fromName", username);
        payload.put("username", username);
        payload.put("fromAvatar", avatar);
        payload.put("avatar", avatar);
        payload.put("content", content);
        payload.put("contentType", contentType);
        payload.put("timestamp", timestamp);
        payload.put("fileUrl", message.getFileUrl() != null ? message.getFileUrl() : content);
        payload.put("url", message.getUrl() != null ? message.getUrl() : content);
        payload.put("fileName", message.getFileName() != null ? message.getFileName() : "");
        payload.put("fileSize", message.getFileSize() != null ? message.getFileSize() : 0L);
        if (message.getDuration() != null && message.getDuration() > 0) {
            payload.put("duration", message.getDuration());
        }
        return payload;
    }

    private List<String> resolveGroupMemberIds(String groupId) {
        try {
            return groupApplicationService.resolveMemberIds(groupId);
        } catch (Exception e) {
            log.error("[Push] 查询群成员失败: groupId={}, err={}", groupId, e.getMessage());
            return List.of();
        }
    }

    private void fallbackToOffline(MessageDTO message) {
        String toUserId = message.getToUserId();
        String msgId = message.getMsgId();

        // P1-9优化：收敛为只使用Redis List信封队列
        try {
            Map<String, String> envelope = ImOfflineQueueService.buildEnvelope(
                msgId,
                message.getFromId() != null ? message.getFromId() : "",
                message.getFromUsername() != null ? message.getFromUsername() : message.getUsername(),
                message.getFromUserPhoto() != null ? message.getFromUserPhoto() : message.getAvatar(),
                message.getContent() != null ? message.getContent() : "",
                message.getContentType() != null ? message.getContentType() : "TEXT",
                message.getType() != null ? message.getType() : "friend",
                message.getToUserId() != null ? message.getToUserId() : "",
                message.getTimestamp() != null ? message.getTimestamp() : System.currentTimeMillis()
            );
            ImOfflineQueueService.withMediaMeta(envelope, message.getFileUrl(), message.getDuration());
            offlineQueueService.enqueue(toUserId, envelope, OFFLINE_TTL_SECONDS);
            log.info("[Push] 离线消息已存入Redis List队列: toUserId={}, msgId={}", toUserId, msgId);
        } catch (Exception e) {
            log.error("[Push] 离线消息存入Redis List队列失败: toUserId={}, msgId={}, err={}",
                    toUserId, msgId, e.getMessage(), e);
        }
    }
}
