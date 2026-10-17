package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.OfflineMessageDTO;
import org.flowengine.application.im.service.ImMessageDeliveryService;
import org.flowengine.application.im.service.ImMessageEndpointService;
import org.flowengine.application.im.service.ImOfflineMessageService;
import org.flowengine.application.im.service.ImOfflineQueueService;
import org.flowengine.infrastructure.im.common.ImPushTypeConstants;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.flowengine.infrastructure.im.service.ImStreamProducerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * IM统一消息端点服务实现
 * <p>
 * 离线补发（20260912）：主路径仅 {@link ImOfflineQueueService}（Redis List）。
 * 仍可选读取 Redis Stream / 内存空实现作兼容，按 msgId 去重。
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
            // G1-5 修复：先读快照（LRANGE）而非直接出队（LPOP），
            // 推送成功后才逐条确认删除；推送失败的消息保留在队列中，下次上线继续补发，
            // 保证离线补发「至少一次投递」语义（旧实现 drain 出队后推送失败即永久丢失）。
            envelopes = offlineMessageService.peekQueue(userId);
        } catch (Exception e) {
            log.error("[IM-Endpoint] 读取 Redis List 离线队列失败，继续后续补发: userId={}, err={}", userId, e.getMessage());
            return;
        }
        if (envelopes == null || envelopes.isEmpty()) return;

        log.info("[IM-Endpoint] Redis List 离线队列取到消息: userId={}, count={}", userId, envelopes.size());
        // 先推送、再统一删除：删除走 Redis List 的「全量过滤重建」，
        // 逐条删除会让 N 条消息的补发退化成 O(N²)
        List<String> pushed = new ArrayList<>(envelopes.size());
        for (Map<String, String> envelope : envelopes) {
            String msgId = envelope.get("msgId");
            if (msgId == null || msgId.isBlank() || !replayed.add(msgId)) continue;
            try {
                realtimePushService.pushToUser(userId, buildFriendMessage(envelope, userId, msgId));
                // 推送成功才计入待删集合
                pushed.add(msgId);
                log.info("[IM-Endpoint] Redis List 离线消息补发成功: userId={}, msgId={}", userId, msgId);
            } catch (Exception e) {
                // 失败不删除，保留在队列待下次补发
                log.error("[IM-Endpoint] Redis List 离线消息补发失败（保留在队列待重试）: userId={}, msgId={}, err={}",
                        userId, msgId, e.getMessage());
            }
        }
        removePushed(userId, pushed, "Redis List");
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
        List<String> pushed = new ArrayList<>(streamMsgs.size());
        for (Map<String, String> m : streamMsgs) {
            String msgId = m.get("msgId");
            if (msgId == null || msgId.isBlank() || !replayed.add(msgId)) continue;
            try {
                long timestamp = parseTimestamp(m.get("timestamp"));
                Map<String, String> envelope = ImOfflineQueueService.buildEnvelope(
                        msgId, "", "", "", m.get("content"), m.get("type"), "friend", userId, timestamp);
                realtimePushService.pushToUser(userId, buildFriendMessage(envelope, userId, msgId));
                pushed.add(msgId);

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
                log.info("[IM-Endpoint] Stream 离线消息补发成功: userId={}, msgId={}", userId, msgId);
            } catch (Exception pushEx) {
                log.error("[IM-Endpoint] Stream 离线消息补发失败: userId={}, msgId={}, err={}",
                        userId, msgId, pushEx.getMessage());
            }
        }
        removePushed(userId, pushed, "Redis Stream");
    }

    /** 从内存队列补发，优先用内存里缓存的完整载体还原发送者。 */
    private void replayFromMemory(String userId, Set<String> replayed) {
        List<OfflineMessageDTO> pending = offlineMessageService.listPending(userId);
        if (pending == null || pending.isEmpty()) {
            log.debug("[IM-Endpoint] 用户{}无内存离线消息", userId);
            return;
        }

        log.info("[IM-Endpoint] 开始补发内存离线消息: userId={}, count={}", userId, pending.size());
        List<String> pushed = new ArrayList<>(pending.size());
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
                pushed.add(msgId);
                log.info("[IM-Endpoint] 内存离线消息补发成功: userId={}, msgId={}", userId, msgId);
            } catch (Exception e) {
                log.error("[IM-Endpoint] 内存离线消息补发失败: userId={}, msgId={}, err={}", userId, msgId, e.getMessage());
            }
        }
        removePushed(userId, pushed, "内存队列");
    }

    /**
     * 清理本轮推送成功的离线消息。
     * <p>
     * 删除动作内部是「LRANGE 全量 → 过滤 → DEL → 逐条 RPUSH 重建」，
     * 在补发循环里逐条调用会让 N 条消息退化成 O(N²)，因此改成整批一次删除。
     * 失败不回滚已推送的结果：消息已送达用户，删除失败只是让它下次再补发一次，
     * 与逐条版的失败表现一致（逐条版的 remove 内部也是吞异常）。
     * </p>
     *
     * @param userId 接收者
     * @param pushed 本轮推送成功的消息ID
     * @param source 来源标识，仅用于日志定位
     */
    private void removePushed(String userId, List<String> pushed, String source) {
        if (pushed == null || pushed.isEmpty()) return;
        try {
            offlineMessageService.removeBatch(userId, pushed);
            log.info("[IM-Endpoint] 离线消息补发后统一清理完成: source={}, userId={}, count={}",
                    source, userId, pushed.size());
        } catch (Exception e) {
            log.error("[IM-Endpoint] 清理已补发离线消息失败（消息保留待下次补发）: source={}, userId={}, count={}, err={}",
                    source, userId, pushed.size(), e.getMessage());
        }
    }

    /**
     * 按结构化实时协议拼装 friend 消息（仅 camelCase）。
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
        String fileUrl = envelope.getOrDefault("fileUrl", "");
        if (fileUrl == null || fileUrl.isBlank()) {
            // VOICE 旧数据可能 content=秒数，不能当 URL
            boolean durationOnly = content != null && content.trim().matches("\\d{1,4}(\\.\\d+)?");
            if (!("VOICE".equalsIgnoreCase(contentType) && durationOnly)) {
                fileUrl = content;
            }
        }
        String fileName = envelope.getOrDefault("fileName", "");
        String fileSize = envelope.getOrDefault("fileSize", "0");
        String duration = envelope.getOrDefault("duration", "");
        long timestamp = parseTimestamp(envelope.get("timestamp"));
        java.util.Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("type", ImPushTypeConstants.FRIEND);
        payload.put("id", toUserId);
        payload.put("msgId", msgId);
        payload.put("fromId", fromId == null ? "" : fromId);
        payload.put("fromName", username);
        payload.put("username", username);
        payload.put("fromAvatar", envelope.getOrDefault("avatar", ""));
        payload.put("avatar", envelope.getOrDefault("avatar", ""));
        payload.put("content", content);
        payload.put("contentType", contentType);
        payload.put("timestamp", timestamp);
        payload.put("fileUrl", fileUrl);
        payload.put("url", fileUrl);
        payload.put("fileName", fileName);
        payload.put("fileSize", fileSize);
        payload.put("offline", true);
        if (duration != null && !duration.isBlank()) {
            try {
                payload.put("duration", Integer.parseInt(duration.trim()));
            } catch (NumberFormatException ignored) {
                // ignore
            }
        }
        return payload;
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
