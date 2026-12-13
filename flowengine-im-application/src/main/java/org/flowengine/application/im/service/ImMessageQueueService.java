package org.flowengine.application.im.service;

import org.flowengine.infrastructure.im.service.ImStreamProducerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * IM消息队列服务 - 集成Redis Stream
 *
 * ：Redis Stream消息队列集成
 *  @ConditionalOnProperty，Redis < 5.0 时不注册（依赖 ImStreamProducerService 也基于 Stream）
 */
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 不支持 Stream 命令，必须保持 stream-enabled=false。
//   关闭后调用方（ImMessageDispatchServiceImpl、NotificationApplicationService 反射调用）需要容忍 bean 缺失。
//   等 Redis 升级到 5.0+ 后再打开，开关位置：flowengine-server/src/main/resources/application.yml → flowengine.im.stream-enabled
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
@Service
public class ImMessageQueueService {
    private static final Logger log = LoggerFactory.getLogger(ImMessageQueueService.class);

    /**
     * 红线保留（第二十波 im9 复核，前提未变）：MQTT/Redis Stream 运行时装配必需类。
     * 本服务的 public 签名已挂 Spring Data Redis 的 {@code RecordId}（sendMessageToQueue 等
     * 五个方法返回值），端口按 §2.6 不得透出框架类型；改端口需先动对外接口面（属功能变更）。
     * R6-6 已把无框架类型的两个读删方法收进 {@code ImStreamProducerPort}，此处仍为实现类。
     */
    private final ImStreamProducerService streamProducer;
    private final RedisTemplate<String, Object> redisTemplate;

    public ImMessageQueueService(
            ImStreamProducerService streamProducer,
            @Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate) {
        this.streamProducer = streamProducer;
        this.redisTemplate = redisTemplate;
    }

    // ==================== 消息发送 ====================

    public RecordId sendMessageToQueue(String fromId, String toUserId, String content) {
        String msgId = generateMsgId();
        String sessionKey = buildSessionKey(fromId, toUserId);

        Map<String, String> message = new HashMap<>();
        message.put("msgId", msgId);
        message.put("fromId", fromId);
        message.put("toUserId", toUserId);
        message.put("sessionKey", sessionKey);
        message.put("content", content);
        message.put("timestamp", String.valueOf(System.currentTimeMillis()));
        message.put("type", "SINGLE");

        RecordId recordId = streamProducer.sendMessage(toUserId, msgId, content);

        log.info("[IM-Queue] 发送单聊消息: msgId={}, from={}, to={}, recordId={}",
                msgId, fromId, toUserId, recordId);

        return recordId;
    }

    public CompletableFuture<RecordId> sendMessageToQueueAsync(String fromId, String toUserId, String content) {
        return CompletableFuture.supplyAsync(() ->
            sendMessageToQueue(fromId, toUserId, content)
        );
    }

    public RecordId sendGroupMessageToQueue(String fromId, String groupId,
                                           List<String> memberIds, String content) {
        String msgId = generateMsgId();

        Map<String, String> message = new HashMap<>();
        message.put("msgId", msgId);
        message.put("fromId", fromId);
        message.put("groupId", groupId);
        message.put("memberIds", String.join(",", memberIds));
        message.put("content", content);
        message.put("timestamp", String.valueOf(System.currentTimeMillis()));
        message.put("type", "GROUP");

        RecordId recordId = streamProducer.sendGroupMessage(groupId, msgId, content, memberIds);

        for (String memberId : memberIds) {
            if (!memberId.equals(fromId)) {
                streamProducer.pushMessage(memberId, msgId, content);
            }
        }

        log.info("[IM-Queue] 发送群消息: msgId={}, from={}, group={}, members={}, recordId={}",
                msgId, fromId, groupId, memberIds.size(), recordId);

        return recordId;
    }

    // ==================== 消息推送 ====================

    public RecordId pushMessageToQueue(String userId, String msgId, String content) {
        RecordId recordId = streamProducer.pushMessage(userId, msgId, content);
        log.debug("[IM-Queue] 推送消息: userId={}, msgId={}, recordId={}", userId, msgId, recordId);
        return recordId;
    }

    public RecordId pushHighPriorityMessageToQueue(String userId, String msgId, String content) {
        RecordId recordId = streamProducer.sendHighPriorityMessage(userId, msgId, content);
        log.info("[IM-Queue] 推送高优先级消息: userId={}, msgId={}, recordId={}", userId, msgId, recordId);
        return recordId;
    }

    public void pushBatchMessagesToQueue(List<String> userIds, String msgId, String content) {
        for (String userId : userIds) {
            pushMessageToQueue(userId, msgId, content);
        }
        log.info("[IM-Queue] 批量推送消息: users={}, msgId={}", userIds.size(), msgId);
    }

    // ==================== 离线消息 ====================

    public RecordId storeOfflineMessage(String userId, String msgId, String content, long ttl) {
        if (ttl <= 0) {
            ttl = 7 * 24 * 60 * 60;
        }

        RecordId recordId = streamProducer.sendOfflineMessage(userId, msgId, content, ttl);

        log.info("[IM-Queue] 存储离线消息: userId={}, msgId={}, ttl={}s, recordId={}",
                userId, msgId, ttl, recordId);

        return recordId;
    }

    public void storeBatchOfflineMessages(List<String> userIds, String msgId, String content, long ttl) {
        if (ttl <= 0) {
            ttl = 7 * 24 * 60 * 60;
        }

        for (String userId : userIds) {
            storeOfflineMessage(userId, msgId, content, ttl);
        }

        log.info("[IM-Queue] 批量存储离线消息: users={}, msgId={}, ttl={}s",
                userIds.size(), msgId, ttl);
    }

    // ==================== 私有方法 ====================

    private String generateMsgId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private String buildSessionKey(String userId1, String userId2) {
        if (userId1.compareTo(userId2) < 0) {
            return userId1 + "_" + userId2;
        } else {
            return userId2 + "_" + userId1;
        }
    }

    // ==================== 监控 ====================

    public Map<String, Object> getQueueStatus() {
        return streamProducer.getAllStreamsStatus();
    }

    public long getQueueLength(String queueType) {
        return switch (queueType) {
            case "send" -> streamProducer.getStreamLength("im:stream:msg:send");
            case "push" -> streamProducer.getStreamLength("im:stream:msg:push");
            case "offline" -> streamProducer.getStreamLength("im:stream:msg:offline");
            case "dlq" -> streamProducer.getStreamLength("im:stream:msg:dlq");
            default -> 0;
        };
    }

    public void trimQueues(long maxLen) {
        streamProducer.trimStream("im:stream:msg:send", maxLen);
        streamProducer.trimStream("im:stream:msg:push", maxLen);
        streamProducer.trimStream("im:stream:msg:offline", maxLen);
        log.info("[IM-Queue] 清理队列: maxLen={}", maxLen);
    }
}
