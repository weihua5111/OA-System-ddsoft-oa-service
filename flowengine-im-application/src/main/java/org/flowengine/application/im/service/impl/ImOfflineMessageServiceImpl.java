package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.OfflineMessageDTO;
import org.flowengine.application.im.service.ImOfflineMessageService;
import org.flowengine.application.im.service.ImMessageStateService;
import org.flowengine.infrastructure.im.service.ImStreamProducerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IM离线消息服务实现
 * <p>
 * 【2026-08-07 修复】除了将消息存到内存 Map，还要写入 Redis Stream 离线队列（{@code STREAM_MSG_OFFLINE}），
 * 这样在用户上线触发 {@code replayOffline} 时可以从 Stream 拉取到所有离线期间产生的消息。
 * <p>
 * 修复背景：
 * <ul>
 *   <li>之前只写入内存 Map，应用重启后消息全部丢失</li>
 *   <li>Redis Stream 的离线队列没有被利用，导致部分路径下的离线消息"孤立"在 Stream 中无法被消费</li>
 *   <li>本次修复做"双写"：内存 + Redis Stream，Stream 失败不影响内存存储（保证主流程）</li>
 * </ul>
 */
@Slf4j
@Service
public class ImOfflineMessageServiceImpl implements ImOfflineMessageService {

    /** 离线消息盐 */
    private static final long OFFLINE_SALT = 0x85F3EFD5CCA5L;

    private final ImMessageStateService stateService;
    /**
     * 【2026-08-07 修复】注入 Stream 生产者，用于将离线消息持久化到 Redis Stream 离线队列。
     * 这样在用户上线时 {@code ImMessageEndpointServiceImpl.replayOffline} 可以从 Stream 中拉取。
     * <p>
     * 【2026-08-07 适配】Redis < 5.0 不支持 Stream 时 producer 不存在（@ConditionalOnProperty），
     * 用 @Nullable + Optional 包装，调用时 streamProducerService.ifPresent(...) 跳过 Stream 写入。
     */
    @Nullable
    private final ImStreamProducerService streamProducerService;

    /** 内存离线消息存储（兼容老路径，进程重启会丢） */
    private final Map<String, List<OfflineMessageDTO>> offlineStore = new ConcurrentHashMap<>();

    /** 【2026-08-07 适配】Redis < 5.0 时 producer 可能为 null，使用 @Autowired(required=false) 注入 */
    @Autowired
    public ImOfflineMessageServiceImpl(
            ImMessageStateService stateService,
            @Nullable ImStreamProducerService streamProducerService) {
        this.stateService = stateService;
        this.streamProducerService = streamProducerService;
    }

    @Override
    public void store(String userId, MessageDTO message, long ttlSeconds) {
        if (userId == null || userId.isBlank() || message == null || message.getMsgId() == null) {
            log.warn("[IM-Offline] store 跳过：userId/msgId 为空");
            return;
        }
        long expireAt = System.currentTimeMillis() + Math.max(ttlSeconds, 60L) * 1000L;
        OfflineMessageDTO dto = new OfflineMessageDTO(
            message.getMsgId(),
            userId,
            message.getContent(),
            message.getContentType(),
            LocalDateTime.now(),
            expireAt
        );
        // 1) 内存存储（保证主流程可用）
        offlineStore.computeIfAbsent(userId, k -> new ArrayList<>()).add(dto);
        // 2) 标记消息已处理
        stateService.markProcessed(message.getMsgId());

        // 3) 【修复】写入 Redis Stream 离线队列，确保进程重启后消息不丢失
        // 【2026-08-07 适配】Redis < 5.0 时 producer 不存在，跳过 Stream 写入（仅保留内存存储）
        // ttl 单位转为毫秒（sendOfflineMessage 接收 long ttl，单位毫秒）
        long ttlMs = Math.max(ttlSeconds, 60L) * 1000L;
        if (streamProducerService == null) {
            log.debug("[IM-Offline] Redis Stream 离线队列跳过（stream-enabled=false 或 producer 未注入）: userId={}, msgId={}",
                    userId, message.getMsgId());
            return;
        }
        try {
            streamProducerService.sendOfflineMessage(userId, message.getMsgId(), message.getContent(), ttlMs);
            log.info("[IM-Offline] 离线消息已双写（内存+Stream）: userId={}, msgId={}, expireAt={}, ttlMs={}",
                    userId, message.getMsgId(), expireAt, ttlMs);
        } catch (Exception e) {
            // Stream 写入失败不影响主流程（内存已有），仅记录日志
            log.warn("[IM-Offline] 离线消息写入 Redis Stream 失败（不影响内存存储）: userId={}, msgId={}, err={}",
                    userId, message.getMsgId(), e.getMessage());
        }
    }

    @Override
    public List<OfflineMessageDTO> listPending(String userId) {
        if (userId == null || userId.isBlank()) return List.of();
        List<OfflineMessageDTO> list = offlineStore.getOrDefault(userId, List.of());
        long now = System.currentTimeMillis();
        return list.stream().filter(m -> m.expireAt() == null || m.expireAt() > now).toList();
    }

    @Override
    public void remove(String userId, String msgId) {
        if (userId == null || msgId == null) return;
        offlineStore.computeIfPresent(userId, (k, list) -> {
            list.removeIf(m -> msgId.equals(m.msgId()));
            return list;
        });
        // 【修复】同步从 Redis Stream 中删除该消息，避免重复推送
        // 【2026-08-07 适配】Redis < 5.0 时 producer 不存在，跳过 Stream 删除
        if (streamProducerService == null) {
            return;
        }
        try {
            streamProducerService.removeOfflineMessage(userId, msgId);
        } catch (Exception e) {
            log.warn("[IM-Offline] 同步删除 Stream 离线消息失败（不影响内存）: userId={}, msgId={}, err={}",
                    userId, msgId, e.getMessage());
        }
    }
}