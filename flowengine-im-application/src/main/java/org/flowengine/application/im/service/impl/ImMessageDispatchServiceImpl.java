package org.flowengine.application.im.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.service.ImMessageDispatchService;
import org.flowengine.application.im.service.ImMessageQueueService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

/**
 * IM统一消息分发服务实现
 * <p>
 * 【2026-08-07 适配】Redis < 5.0 不支持 Stream 时 ImMessageQueueService 不存在（其内部也用 Stream），
 * 用 @Nullable 注入；分发方法先判断非空再调用，否则仅记录日志（消息丢失兜底由其他通道承担）。
 */
@Slf4j
@Service
public class ImMessageDispatchServiceImpl implements ImMessageDispatchService {

    @Nullable
    private final ImMessageQueueService messageQueueService;

    /** 【2026-08-07 适配】Redis < 5.0 时 ImMessageQueueService 可能为 null */
    @Autowired
    public ImMessageDispatchServiceImpl(@Nullable ImMessageQueueService messageQueueService) {
        this.messageQueueService = messageQueueService;
    }

    @Override
    public void dispatch(MessageDTO message) {
        if (message == null || message.getMsgId() == null) return;
        // 【2026-08-07 适配】Redis < 5.0 时跳过 Stream 队列分发
        if (messageQueueService == null) {
            log.debug("[IM-Dispatch] 实时分发跳过（ImMessageQueueService 未注入）: msgId={}", message.getMsgId());
            return;
        }
        try {
            String targetUserId = message.getToUserId();
            if (targetUserId != null && !targetUserId.isBlank()) {
                messageQueueService.pushMessageToQueue(targetUserId, message.getMsgId(), message.getContent());
            }
        } catch (Exception e) {
            log.warn("[IM-Dispatch] 实时分发失败: msgId={}, err={}", message.getMsgId(), e.getMessage());
        }
    }

    @Override
    public void ack(String msgId, String userId, String status) {
        log.info("[IM-Dispatch] ACK: msgId={}, userId={}, status={}", msgId, userId, status);
    }

    @Override
    public void dispatchOffline(String userId, MessageDTO message) {
        if (message == null || userId == null) return;
        // 【2026-08-07 适配】Redis < 5.0 时跳过 Stream 离线存储
        if (messageQueueService == null) {
            log.debug("[IM-Dispatch] 离线补偿跳过（ImMessageQueueService 未注入）: msgId={}, userId={}",
                    message.getMsgId(), userId);
            return;
        }
        try {
            messageQueueService.storeOfflineMessage(userId, message.getMsgId(), message.getContent(), 7 * 24 * 60 * 60L);
        } catch (Exception e) {
            log.warn("[IM-Dispatch] 离线补偿失败: msgId={}, userId={}, err={}", message.getMsgId(), userId, e.getMessage());
        }
    }
}
