package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.OfflineMessageDTO;
import org.flowengine.application.im.service.ImMessageDeliveryService;
import org.flowengine.application.im.service.ImMessageEndpointService;
import org.flowengine.application.im.service.ImOfflineMessageService;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.service.ImStreamProducerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * IM统一消息端点服务实现
 * <p>
 * 【2026-08-07 修复】在补发离线消息时，除了从内存中的 {@link ImOfflineMessageService#listPending} 读取，
 * 还要从 Redis Stream 的离线队列中读取，以确保用户在断线期间写入但还没来得及投递的消息不丢失。
 * <p>
 * 修复背景：
 * <ul>
 *   <li>{@link ImStreamProducerService#sendOfflineMessage} 在用户离线时会写入 Redis Stream</li>
 *   <li>但原来的 {@code replayOffline} 只从内存 {@code offlineStore} 读取，Redis Stream 中的消息无法被消费</li>
 *   <li>本次修复在重放前先从 Stream 读取，逐一推送并删除；然后再从内存读取进行重放（双保险）</li>
 * </ul>
 */
@Slf4j
@Service
public class ImMessageEndpointServiceImpl implements ImMessageEndpointService {

    private final ImMessageDeliveryService deliveryService;
    private final ImOfflineMessageService offlineMessageService;
    private final ImSseService sseService;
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
            ImSseService sseService,
            @Nullable ImStreamProducerService streamProducerService) {
        this.deliveryService = deliveryService;
        this.offlineMessageService = offlineMessageService;
        this.sseService = sseService;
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

        // ============ 1. 先从 Redis Stream 离线队列中读取并推送 ============
        // 【修复】解决离线消息补发时只从内存读取、与 Redis Stream 离线队列脱节的问题。
        // 用户在断线期间，sendOfflineMessage 会写入 Redis Stream；用户上线时需要从这里拉取。
        // 【2026-08-07 适配】Redis < 5.0 时 producer 不存在，跳过整个 Stream 补发逻辑
        if (streamProducerService != null) {
        try {
            List<Map<String, String>> streamMsgs = streamProducerService.readOfflineMessages(userId);
            if (streamMsgs != null && !streamMsgs.isEmpty()) {
                log.info("[IM-Endpoint] 从 Redis Stream 读取到离线消息: userId={}, count={}", userId, streamMsgs.size());
                for (Map<String, String> m : streamMsgs) {
                    try {
                        String msgId = m.get("msgId");
                        String content = m.get("content");
                        String type = m.get("type");
                        String recordId = m.get("recordId");
                        String timestampStr = m.get("timestamp");
                        long timestamp;
                        try {
                            timestamp = timestampStr != null && !timestampStr.isBlank()
                                    ? Long.parseLong(timestampStr) : System.currentTimeMillis();
                        } catch (NumberFormatException nfe) {
                            timestamp = System.currentTimeMillis();
                        }

                        // 推送 Stream 中的离线消息
                        sseService.pushFriendMessage(
                                0L,            // fromId 未知
                                "系统消息",      // fromUsername
                                "",            // fromAvatar
                                userId,
                                content,
                                type,
                                msgId,
                                timestamp
                        );

                        // 推送成功后从 Stream 中删除该消息（避免重复推送）
                        if (recordId != null && !recordId.isBlank()) {
                            try {
                                streamProducerService.removeOfflineMessage(userId, msgId);
                            } catch (Exception delEx) {
                                log.warn("[IM-Endpoint] 删除 Stream 离线消息失败（不影响主流程）: userId={}, msgId={}, err={}",
                                        userId, msgId, delEx.getMessage());
                            }
                        }
                        log.info("[IM-Endpoint] Stream 离线消息推送成功: userId={}, msgId={}", userId, msgId);
                    } catch (Exception pushEx) {
                        log.error("[IM-Endpoint] Stream 离线消息推送失败: userId={}, err={}",
                                userId, pushEx.getMessage(), pushEx);
                        // 继续处理下一条
                    }
                }
            } else {
                log.debug("[IM-Endpoint] Redis Stream 中无离线消息: userId={}", userId);
            }
        } catch (Exception e) {
            // Stream 读取失败不应阻塞内存离线消息的重放
            log.error("[IM-Endpoint] 读取 Redis Stream 离线消息失败，继续内存补发: userId={}, err={}",
                    userId, e.getMessage(), e);
        }
        } // end of if (streamProducerService != null)

        // ============ 2. 从内存中读取离线消息并推送 ============
        // 内存中的离线消息是更早期的存储（兼容老路径），双保险机制
        List<OfflineMessageDTO> pending = offlineMessageService.listPending(userId);
        if (pending == null || pending.isEmpty()) {
            log.debug("[IM-Endpoint] 用户{}无内存离线消息", userId);
            return;
        }

        log.info("[IM-Endpoint] 开始补发内存离线消息: userId={}, count={}", userId, pending.size());

        // 逐条推送并删除
        for (OfflineMessageDTO item : pending) {
            try {
                // 构建时间戳
                Long timestamp = item.createdAt() != null
                        ? item.createdAt().atZone(java.time.ZoneOffset.ofHours(8)).toInstant().toEpochMilli()
                        : System.currentTimeMillis();

                // 通过 SSE 推送
                sseService.pushFriendMessage(
                        0L,  // fromId 未知
                        "系统消息",  // fromUsername
                        "",   // fromAvatar
                        userId,
                        item.content(),
                        item.contentType(),
                        item.msgId(),
                        timestamp
                );

                // 删除已推送的消息
                offlineMessageService.remove(userId, item.msgId());
                log.info("[IM-Endpoint] 内存离线消息推送成功: userId={}, msgId={}", userId, item.msgId());

            } catch (Exception e) {
                log.error("[IM-Endpoint] 内存离线消息推送失败: userId={}, msgId={}, err={}",
                        userId, item.msgId(), e.getMessage());
                // 继续处理下一条
            }
        }

        log.info("[IM-Endpoint] 离线消息补发完成: userId={}, total={}", userId, pending.size());
    }
}