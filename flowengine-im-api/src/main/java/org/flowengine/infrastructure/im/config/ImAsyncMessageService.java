package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * IM 异步消息服务（STOMP / SimpMessagingTemplate 遗留路径）
 * <p>
 * 20260912：默认不下线装配；主路径已用 native WS / SSE / Polling。
 * 仅当 {@code flowengine.im.legacy-stomp-enabled=true} 时启用。
 *
 * @author 陈伟华
 * @deprecated 使用 {@code ImRealtimePushService}
 */
@Deprecated
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.im", name = "legacy-stomp-enabled", havingValue = "true")
public class ImAsyncMessageService {

    private final SimpMessagingTemplate messagingTemplate;

    @Async("imMessageExecutor")
    public void pushMessageAsync(String userId, Object message) {
        try {
            String destination = "/queue/chating";
            messagingTemplate.convertAndSendToUser(userId, destination, message);
            log.debug("[IM-Async] 异步推送消息， userId={}", userId);
        } catch (Exception e) {
            log.error("[IM-Async] 推送消息失败， userId={}, error={}", userId, e.getMessage(), e);
        }
    }

    @Async("imMessageExecutor")
    public void broadcastToGroupAsync(String groupId, Object message) {
        try {
            String destination = "/topic/group/" + groupId;
            messagingTemplate.convertAndSend(destination, message);
            log.debug("[IM-Async] 群组广播消息， groupId={}", groupId);
        } catch (Exception e) {
            log.error("[IM-Async] 群组广播失败， groupId={}, error={}", groupId, e.getMessage(), e);
        }
    }

    /**
     * 异步发送已读回执
     *
     * @param fromUserId 发送者ID（当前用户）
     * @param msgId 消息ID
     * @param toUserId 接收者ID（消息发送者）
     */
    @Async("imMessageExecutor")
    public void sendReadReceiptAsync(String fromUserId, String msgId, String toUserId) {
        try {
            String destination = "/queue/read";
            Map<String, Object> receipt = new HashMap<>();
            receipt.put("type", "read");
            receipt.put("msgId", msgId);
            receipt.put("readerId", fromUserId);
            receipt.put("timestamp", System.currentTimeMillis());
            messagingTemplate.convertAndSendToUser(toUserId, destination, receipt);
            log.debug("[IM-Async] 发送已读回执， fromUserId={}, msgId={}, toUserId={}", fromUserId, msgId, toUserId);
        } catch (Exception e) {
            log.error("[IM-Async] 发送已读回执失败， fromUserId={}, msgId={}, error={}", fromUserId, msgId, e.getMessage(), e);
        }
    }
}
