package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.OfflineMessageDTO;
import org.flowengine.application.im.service.ImMessageDeliveryService;
import org.flowengine.application.im.service.ImMessageEndpointService;
import org.flowengine.application.im.service.ImOfflineMessageService;
import org.flowengine.application.im.service.ImOfflineQueueService;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.flowengine.infrastructure.im.service.ImStreamProducerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * IM统一消息端点服务实现
 * <p>
 * 离线补发顺序（20260902 调整）：Redis List 队列 → Redis Stream 队列 → 内存队列。
 * <ul>
 *   <li>Redis List 队列信息最完整（带发送者昵称/头像/消息类型），且能扛进程重启，排第一；</li>
 *   <li>Stream 队列是老路径，Redis 5.0+ 环境才有，排第二；</li>
 *   <li>内存队列只在 Redis 完全不可用时才有内容，作为最后兜底。</li>
 * </ul>
 * 三条路可能给出同一条消息，用 msgId 去重后再推，避免前端重复渲染。
 * 推送统一走 {@link ImRealtimePushService}，保证走 WebSocket 策略的客户端也能收到补发消息。
 *
 * @author FlowEngine
 */
@Slf4j
@Service
public class ImMessageEndpointServiceImpl implements ImMessageEndpointService {

    private final ImMessageDeliveryService deliveryService;
    private final ImOfflineMessageService offlineMessageService;
    private final ImRealtimePushService realtimePushService;
    /**
     * 【修复】注入 Stream 生产者，用于补发离线消息时从 Redis Stream 读取并清除消息。
     * <p>
     * 【2026-08-07 适配】Redis < 5.0 不支持 Stream 时 producer 不存在，用 @Nullable 包装。
     */
    @Nullable
    private final ImStreamProducerService streamProducerService;

    /** 【2026-08-07 适配】Redis < 5.0 时 producer 可能为 null */
    @Autowired
    public ImMessageEndpointServiceImpl(
            ImMessageDeliveryService deliveryService,
            ImOfflineMessageService offlineMessageService,
            ImRealtimePushService realtimePushService,
            @Nullable ImStreamProducerService streamProducerService) {
        this.deliveryService = deliveryService;
        this.offlineMessageService = offlineMessageService;
        this.realtimePushService = realtimePushService;
        this.streamProducerService = streamProducerService;
    }

    @Override
    public MessageDTO sendAndDeliver(MessageDTO message) {
        if (message == null) return null;
        deliveryService.deliver(message);
        return message;
    }

    @Override
    public void replayOffline(String userId) {
        if (userId == null || userId.isBlank()) {
            log.warn("[IM-Endpoint] replayOffline 跳过：userId 为空");
            return;
        }

        // 三个来源可能给出同一条消息，统一按 msgId 去重
        Set<String> replayed = new HashSet<>();

        // ============ 1. Redis List 离线队列（信息最完整，优先补发）============
        replayFromRedisQueue(userId, replayed);

        // ============ 2. Redis Stream 离线队列（老路径）============
        replayFromStream(userId, replayed);

        // ============ 3. 内存队列（Redis 不可用时的兜底）============
        replayFromMemory(userId, replayed);
    }

    /** 从 Redis List 队列补发：载体带完整发送者信息，能还原成正常消息而不是「系统消息」。 */
    private void replayFromRedisQueue(String userId, Set<String> replayed) {
        List<Map<String, String>> envelopes;
        try {
            envelopes = offlineMessageService.drainQueue(userId);
        } catch (Exception e) {
            log.error("[IM-Endpoint] 读取 Redis List 离线队列失败，继续后续补发: userId={}, err={}", userId, e.getMessage());
            return;
        }
        if (envelopes == null || envelopes.isEmpty()) return;

        log.info("[IM-Endpoint] Redis List 离线队列取到消息: userId={}, count={}", userId, envelopes.size());
        for (Map<String, String> envelope : envelopes) {
            String msgId = envelope.get("msgId");
            if (msgId == null || msgId.isBlank() || !replayed.add(msgId)) continue;
            try {
                realtimePushService.pushToUser(userId, buildFriendMessage(envelope, userId, msgId));
                offlineMessageService.remove(userId, msgId);
                log.info("[IM-Endpoint] Redis List 离线消息补发成功: userId={}, msgId={}", userId, msgId);
            } catch (Exception e) {
                log.error("[IM-Endpoint] Redis List 离线消息补发失败: userId={}, msgId={}, err={}",
                        userId, msgId, e.getMessage());
            }
        }
    }

    /** 从 Redis Stream 补发。Stream 里只有 content，发送者信息缺失，只能标注为未知。 */
    private void replayFromStream(String userId, Set<String> replayed) {
        if (streamProducerService == null) return;
        List<Map<String, String>> streamMsgs;
        try {
            streamMsgs = streamProducerService.readOfflineMessages(userId);
        } catch (Exception e) {
            // Stream 读取失败不应阻塞后续补发
            log.error("[IM-Endpoint] 读取 Redis Stream 离线消息失败，继续补发: userId={}, err={}", userId, e.getMessage());
            return;
        }
        if (streamMsgs == null || streamMsgs.isEmpty()) return;

        log.info("[IM-Endpoint] 从 Redis Stream 读取到离线消息: userId={}, count={}", userId, streamMsgs.size());
        for (Map<String, String> m : streamMsgs) {
            String msgId = m.get("msgId");
            if (msgId == null || msgId.isBlank() || !replayed.add(msgId)) continue;
            try {
                long timestamp = parseTimestamp(m.get("timestamp"));
                Map<String, String> envelope = ImOfflineQueueService.buildEnvelope(
                        msgId, "", "", "", m.get("content"), m.get("type"), "friend", userId, timestamp);
                realtimePushService.pushToUser(userId, buildFriendMessage(envelope, userId, msgId));

                // 推送成功后从 Stream 中删除，避免下次上线重复推送
                String recordId = m.get("recordId");
                if (recordId != null && !recordId.isBlank()) {
                    try {
                        streamProducerService.removeOfflineMessage(userId, msgId);
                    } catch (Exception delEx) {
                        log.warn("[IM-Endpoint] 删除 Stream 离线消息失败（不影响主流程）: userId={}, msgId={}, err={}",
                                userId, msgId, delEx.getMessage());
                    }
                }
                offlineMessageService.remove(userId, msgId);
                log.info("[IM-Endpoint] Stream 离线消息补发成功: userId={}, msgId={}", userId, msgId);
            } catch (Exception pushEx) {
                log.error("[IM-Endpoint] Stream 离线消息补发失败: userId={}, msgId={}, err={}",
                        userId, msgId, pushEx.getMessage());
            }
        }
    }

    /** 从内存队列补发，优先用内存里缓存的完整载体还原发送者。 */
    private void replayFromMemory(String userId, Set<String> replayed) {
        List<OfflineMessageDTO> pending = offlineMessageService.listPending(userId);
        if (pending == null || pending.isEmpty()) {
            log.debug("[IM-Endpoint] 用户{}无内存离线消息", userId);
            return;
        }

        log.info("[IM-Endpoint] 开始补发内存离线消息: userId={}, count={}", userId, pending.size());
        for (OfflineMessageDTO item : pending) {
            String msgId = item.msgId();
            if (msgId == null || !replayed.add(msgId)) continue;
            try {
                // 内存里存过完整载体就还原真实发送者，否则退回「系统消息」占位
                Map<String, String> cached = offlineMessageService.getEnvelope(msgId);
                Map<String, String> envelope = cached != null
                        ? cached
                        : ImOfflineQueueService.buildEnvelope(
                                msgId, "0", "系统消息", "", item.content(), item.contentType(), "friend", userId,
                                item.createdAt() != null
                                        ? item.createdAt().atZone(java.time.ZoneOffset.ofHours(8)).toInstant().toEpochMilli()
                                        : System.currentTimeMillis());

                realtimePushService.pushToUser(userId, buildFriendMessage(envelope, userId, msgId));
                offlineMessageService.remove(userId, msgId);
                log.info("[IM-Endpoint] 内存离线消息补发成功: userId={}, msgId={}", userId, msgId);
            } catch (Exception e) {
                log.error("[IM-Endpoint] 内存离线消息补发失败: userId={}, msgId={}, err={}", userId, msgId, e.getMessage());
            }
        }
    }

    /**
     * 按结构化实时协议拼装 friend 消息（非 LayIM）。
     * 标准字段：msgId/fromId/content/contentType/timestamp；fromid/cid 为过渡别名。
     */
    private Map<String, Object> buildFriendMessage(Map<String, String> envelope, String toUserId, String msgId) {
        String fromId = envelope.getOrDefault("fromId", "");
        String username = envelope.getOrDefault("fromUsername", "");
        // 发送者信息缺失时给个可读占位，不要让前端渲染成空名字
        if (username == null || username.isBlank()) {
            username = fromId == null || fromId.isBlank() ? "系统消息" : "用户" + fromId;
        }
        String content = envelope.getOrDefault("content", "");
        String contentType = envelope.getOrDefault("contentType", "TEXT");
        String fileUrl = envelope.getOrDefault("fileUrl", content);
        String fileName = envelope.getOrDefault("fileName", "");
        String fileSize = envelope.getOrDefault("fileSize", "0");
        long timestamp = parseTimestamp(envelope.get("timestamp"));
        return Map.ofEntries(
                Map.entry("type", "friend"),
                Map.entry("id", toUserId),
                Map.entry("msgId", msgId),
                Map.entry("cid", msgId),
                Map.entry("fromId", fromId == null ? "" : fromId),
                Map.entry("fromid", fromId == null ? "" : fromId),
                Map.entry("fromName", username),
                Map.entry("username", username),
                Map.entry("fromAvatar", envelope.getOrDefault("avatar", "")),
                Map.entry("avatar", envelope.getOrDefault("avatar", "")),
                Map.entry("content", content),
                Map.entry("contentType", contentType),
                Map.entry("timestamp", timestamp),
                Map.entry("fileUrl", fileUrl),
                Map.entry("url", fileUrl),
                Map.entry("fileName", fileName),
                Map.entry("fileSize", fileSize),
                Map.entry("offline", true)
        );
    }

    private long parseTimestamp(String raw) {
        if (raw == null || raw.isBlank()) return System.currentTimeMillis();
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return System.currentTimeMillis();
        }
    }
}
