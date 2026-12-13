package org.flowengine.application.im.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImOfflineQueueService;
import org.flowengine.application.im.service.ImPushService;
import org.flowengine.application.im.service.ImRealtimePayloadBuilder;
import org.flowengine.im.domain.model.value.ImGroupPushResult;
import org.flowengine.im.domain.repository.ImRealtimePushPort;
import org.flowengine.im.domain.repository.ImStreamProducerPort;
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
 * {@code pushWithFallback} 统一走 {@link ImRealtimePushPort}
 * （WebSocket + SSE + Polling），修复「HTTP 发信、WS 在线收不到」；失败再写离线队列。
 * <p>
 * 离线仅写 {@link ImOfflineQueueService}（Redis List）。
 *
 */
@Slf4j
@Service
public class ImPushServiceImpl implements ImPushService {

    /**
     * 第二十波 im9 端口化：原注入实现类 {@code ImStreamProducerService} 只为调用
     * {@code pushMessage}，其返回的 Spring Data Redis {@code RecordId} 在本类从未被使用，
     * 故按 §2.6 把 RecordId 留在 infra 侧、端口只暴露 void 写入口径。
     * {@code @Nullable} 必须保留：Redis 版本不足时该 Bean 整体不注册（@ConditionalOnProperty），
     * 端口与实现类同一 Bean，缺席语义逐字不变。
     */
    @Nullable
    private final ImStreamProducerPort streamProducerService;
    private final ImOfflineQueueService offlineQueueService;
    private final ImRealtimePushPort realtimePushService;
    private final ImGroupApplicationService groupApplicationService;

    private static final long OFFLINE_TTL_SECONDS = 7L * 24 * 60 * 60;

    @Autowired
    public ImPushServiceImpl(
            @Nullable ImStreamProducerPort streamProducerService,
            ImOfflineQueueService offlineQueueService,
            ImRealtimePushPort realtimePushService,
            @Lazy ImGroupApplicationService groupApplicationService) {
        this.streamProducerService = streamProducerService;
        this.offlineQueueService = offlineQueueService;
        this.realtimePushService = realtimePushService;
        this.groupApplicationService = groupApplicationService;
    }

    @Override
    @Async("imPushExecutor")
    public void pushToWebSocketAsync(MessageDTO message) {
        // 与 pushWithFallback 对齐，走三通道门面（方法名历史遗留）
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
                streamProducerService.pushMessageToStream(toUserId, message.getMsgId(), message.getContent());
            } catch (Exception e) {
                log.warn("[Push] Stream推送失败（不影响实时通道）: toUserId={}, msgId={}, err={}",
                        toUserId, message.getMsgId(), e.getMessage());
            }
        }

        Map<String, Object> payload = ImRealtimePayloadBuilder.build(message, toUserId);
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

            // 同账号多端同步——发信方其它浏览器/Tab 也要立刻看到自己发出的消息。
            String fromId = message.getFromId();
            if (fromId != null && !fromId.isBlank() && !fromId.equals(toUserId)) {
                Map<String, Object> senderPayload = ImRealtimePayloadBuilder.build(message, toUserId);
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
            ImGroupPushResult result;
            try {
                result = realtimePushService.pushToGroupDetailed(memberIds, payload, exclude);
            } catch (Exception e) {
                // P2-16: 线程池拒绝时触发离线兜底
                log.warn("[Push] 群消息实时投递异常，全部触发离线兜底: groupId={}, msgId={}, err={}", 
                    groupId, message.getMsgId(), e.getMessage());
                result = new ImGroupPushResult(0, memberIds);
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
            Map<String, Object> senderPayload = ImRealtimePayloadBuilder.build(message, groupId);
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
        // 群消息离线副本必须带上群ID，否则前端按发送人ID当群ID查名册
        copy.setGroupId(source.getGroupId());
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
