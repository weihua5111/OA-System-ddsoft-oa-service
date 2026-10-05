package org.flowengine.application.im.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.OfflineMessageDTO;
import org.flowengine.application.im.service.ImOfflineMessageService;
import org.flowengine.application.im.service.ImOfflineQueueService;
import org.flowengine.application.im.service.ImMessageStateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IM 离线消息服务。
 * <p>
 * 20260912：主持久化通道收敛为 {@link ImOfflineQueueService}（Redis List 信封）。
 * 内存 Map 仅作同进程补发加速缓存（有上限），不再依赖 Stream 双写。
 */
@Slf4j
@Service
public class ImOfflineMessageServiceImpl implements ImOfflineMessageService {

    private static final int MAX_MEMORY_ENVELOPES = 2000;

    private final ImMessageStateService stateService;
    private final ImOfflineQueueService offlineQueueService;

    /** 同进程补发加速：msgId -> envelope（有上限，非权威存储） */
    private final Map<String, Map<String, String>> envelopeStore = new ConcurrentHashMap<>();

    @Autowired
    public ImOfflineMessageServiceImpl(
            ImMessageStateService stateService,
            ImOfflineQueueService offlineQueueService) {
        this.stateService = stateService;
        this.offlineQueueService = offlineQueueService;
    }

    @Override
    public void store(String userId, MessageDTO message, long ttlSeconds) {
        if (userId == null || userId.isBlank() || message == null || message.getMsgId() == null) {
            log.warn("[IM-Offline] store 跳过：userId/msgId 为空");
            return;
        }
        stateService.markProcessed(message.getMsgId());
        stateService.addPendingOfflineMessage(userId, message.getMsgId());

        Map<String, String> envelope = ImOfflineQueueService.buildEnvelope(
                message.getMsgId(),
                message.getFromId(),
                message.getFromUsername(),
                message.getFromUserPhoto(),
                message.getContent(),
                message.getContentType(),
                message.getType(),
                message.getToUserId(),
                resolveTimestamp(message)
        );
        putEnvelopeCache(message.getMsgId(), envelope);
        offlineQueueService.enqueue(userId, envelope, Math.max(ttlSeconds, 60L));
        log.info("[IM-Offline] 离线消息已写入 Redis List: userId={}, msgId={}", userId, message.getMsgId());
    }

    private void putEnvelopeCache(String msgId, Map<String, String> envelope) {
        if (envelopeStore.size() >= MAX_MEMORY_ENVELOPES) {
            // 简单淘汰：清一半（非 LRU，仅防无界）
            int i = 0;
            for (String k : envelopeStore.keySet()) {
                envelopeStore.remove(k);
                if (++i >= MAX_MEMORY_ENVELOPES / 2) break;
            }
        }
        envelopeStore.put(msgId, envelope);
    }

    @Override
    public Map<String, String> getEnvelope(String msgId) {
        return msgId == null ? null : envelopeStore.get(msgId);
    }

    @Override
    public List<Map<String, String>> drainQueue(String userId) {
        return offlineQueueService.drain(userId);
    }

    @Override
    public List<Map<String, String>> peekQueue(String userId) {
        return offlineQueueService.peek(userId);
    }

    private long resolveTimestamp(MessageDTO message) {
        if (message.getTimestamp() != null) {
            return message.getTimestamp();
        }
        if (message.getSendTime() != null) {
            return message.getSendTime().atZone(java.time.ZoneOffset.ofHours(8)).toInstant().toEpochMilli();
        }
        return System.currentTimeMillis();
    }

    @Override
    public List<OfflineMessageDTO> listPending(String userId) {
        // 20260912：内存队列已废弃；权威补发走 drainQueue(Redis List)
        return List.of();
    }

    @Override
    public void remove(String userId, String msgId) {
        if (userId == null || msgId == null) return;
        envelopeStore.remove(msgId);
        stateService.removePendingOfflineMessage(userId, msgId);
        offlineQueueService.remove(userId, msgId);
    }

    @Override
    public void removeBatch(String userId, Collection<String> msgIds) {
        if (userId == null || msgIds == null || msgIds.isEmpty()) return;
        // 去重后再交给各层，避免同一 msgId 重复进集合 / 重复触发队列重建
        List<String> targets = msgIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .toList();
        if (targets.isEmpty()) return;
        for (String msgId : targets) {
            envelopeStore.remove(msgId);
        }
        stateService.removePendingOfflineMessages(userId, targets);
        offlineQueueService.removeBatch(userId, targets);
    }
}
