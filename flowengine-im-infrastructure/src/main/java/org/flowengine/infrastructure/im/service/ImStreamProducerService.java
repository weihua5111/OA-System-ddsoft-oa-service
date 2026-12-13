package org.flowengine.infrastructure.im.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.repository.ImStreamProducerPort;
import org.flowengine.infrastructure.im.config.ImRedisStreamConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Redis Stream消息生产者服务
 * <p>
 * 提供Redis Stream消息发送、推送、离线消息等功能。
 * 支持：
 * - 消息持久化到Redis Stream
 * - 消费者组可靠投递
 * - 消息TTL自动过期
 * - 群组消息批量处理
 * - 死信队列处理
 * <p>
 * 【2026-08-07 修复】Stream Key 与消费者组名统一使用 ImRedisStreamConfig 常量，
 * 解决生产者/消费者 Key 不匹配导致消息无法消费的问题。
 *
 */
// 与 ImRedisStreamConfig 保持一致：仅当启用 Redis Stream 时才注册，避免 imStreamTemplate Bean 缺失导致启动失败
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 不支持 XREADGROUP/XADD 等 Stream 命令，必须保持 stream-enabled=false。
//   等 Redis 升级到 5.0+ 后再打开，开关位置：flowengine-server/src/main/resources/application.yml → flowengine.im.stream-enabled
@Slf4j
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
@Service
@Primary
public class ImStreamProducerService implements ImStreamProducerPort {

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @Autowired
    public ImStreamProducerService(RedisTemplate<String, Object> redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    // ==================== Stream常量 ====================
    // 【修复】统一使用 ImRedisStreamConfig 中定义的 Stream Key 和消费者组名，
    // 确保与 ImMessageConsumer、ImMessageRetryService 等消费端一致。
    //
    // Stream Key 对照表：
    //   sendMessage()          → STREAM_MSG_SEND    (im:stream:msg:send)
    //   pushMessage()          → STREAM_MSG_PUSH    (im:stream:msg:push)
    //   sendGroupMessage()     → STREAM_MSG_SEND    (im:stream:msg:send)
    //   sendOfflineMessage()   → STREAM_MSG_OFFLINE (im:stream:msg:offline)
    //   sendToDeadLetterQueue()→ STREAM_MSG_DLQ     (im:stream:msg:dlq)
    //
    // 消费者组对照表：
    //   STREAM_MSG_SEND    → GROUP_MSG_SEND    (im:group:msg:send)
    //   STREAM_MSG_PUSH    → GROUP_MSG_PUSH    (im:group:msg:push)
    //   STREAM_MSG_OFFLINE → GROUP_MSG_OFFLINE (im:group:msg:offline)

    /** 消息发送Stream Key（对齐 ImRedisStreamConfig.STREAM_MSG_SEND） */
    private static final String STREAM_KEY_SEND = ImRedisStreamConfig.STREAM_MSG_SEND;

    /** 消息推送Stream Key（对齐 ImRedisStreamConfig.STREAM_MSG_PUSH） */
    private static final String STREAM_KEY_PUSH = ImRedisStreamConfig.STREAM_MSG_PUSH;

    /** 离线消息Stream Key（对齐 ImRedisStreamConfig.STREAM_MSG_OFFLINE） */
    private static final String STREAM_KEY_OFFLINE = ImRedisStreamConfig.STREAM_MSG_OFFLINE;

    /** 死信队列Stream Key（对齐 ImRedisStreamConfig.STREAM_MSG_DLQ） */
    private static final String STREAM_KEY_DLQ = ImRedisStreamConfig.STREAM_MSG_DLQ;

    /** 高优先级消息Stream Key */
    private static final String STREAM_KEY_HIGH_PRIORITY = "im:stream:msg:priority";

    // ==================== TTL常量 ====================

    private static final int MESSAGE_TTL_DAYS = 7;
    private static final int OFFLINE_TTL_DAYS = 7;

    // ==================== 统计 ====================

    private static final AtomicLong sendCount = new AtomicLong(0);
    private static final AtomicLong pushCount = new AtomicLong(0);
    private static final AtomicLong offlineCount = new AtomicLong(0);
    private static final AtomicLong dlqCount = new AtomicLong(0);

    /**
     * 初始化消费者组
     * 【修复】使用 ImRedisStreamConfig 中定义的消费者组名，确保与消费端一致
     */
    @jakarta.annotation.PostConstruct
    public void initConsumerGroups() {
        try {
            initConsumerGroup(STREAM_KEY_SEND, ImRedisStreamConfig.GROUP_MSG_SEND);
            initConsumerGroup(STREAM_KEY_PUSH, ImRedisStreamConfig.GROUP_MSG_PUSH);
            initConsumerGroup(STREAM_KEY_OFFLINE, ImRedisStreamConfig.GROUP_MSG_OFFLINE);
            log.info("[StreamProducer] 消费者组初始化完成（已对齐 ImRedisStreamConfig）");
        } catch (Exception e) {
            log.warn("[StreamProducer] 消费者组初始化失败，可能已存在: {}", e.getMessage());
        }
    }

    private void initConsumerGroup(String streamKey, String groupName) {
        try {
            Boolean exists = redisTemplate.hasKey(streamKey);
            if (!Boolean.TRUE.equals(exists)) {
                Map<String, String> initMsg = new HashMap<>();
                initMsg.put("init", "true");
                MapRecord<String, String, String> record = MapRecord.create(streamKey, initMsg);
                redisTemplate.opsForStream().add(record);
                redisTemplate.opsForStream().delete(streamKey, "0-0");
            }
            redisTemplate.opsForStream().createGroup(streamKey, ReadOffset.from("0"), groupName);
        } catch (Exception e) {
            log.debug("[StreamProducer] 创建消费者组失败（可能已存在）: stream={}, group={}, error={}",
                    streamKey, groupName, e.getMessage());
        }
    }

    /**
     * 发送消息到Stream（消息落库后调用）
     */
    public RecordId sendMessage(String userId, String msgId, String content) {
        try {
            Map<String, String> streamData = buildMessageData(userId, msgId, content, "send");
            MapRecord<String, String, String> record = MapRecord.create(STREAM_KEY_SEND, streamData);
            RecordId recordId = redisTemplate.opsForStream().add(record);
            redisTemplate.expire(STREAM_KEY_SEND, Duration.ofDays(MESSAGE_TTL_DAYS));
            sendCount.incrementAndGet();
            log.debug("[StreamProducer] 发送消息成功: userId={}, msgId={}, recordId={}", userId, msgId, recordId);
            return recordId != null ? recordId : RecordId.of("0-0");
        } catch (Exception e) {
            log.error("[StreamProducer] 发送消息失败: userId={}, msgId={}, error={}", userId, msgId, e.getMessage(), e);
            // 【修复】抛出异常让上层感知并触发补偿，不再吞掉错误
            throw new RuntimeException("发送消息到Stream失败: userId=" + userId + ", msgId=" + msgId, e);
        }
    }

    /**
     * 发送群组消息
     */
    public RecordId sendGroupMessage(String groupId, String msgId, String content, List<String> memberIds) {
        try {
            List<RecordId> recordIds = new ArrayList<>();
            for (String memberId : memberIds) {
                Map<String, String> streamData = buildMessageData(memberId, msgId, content, "group");
                streamData.put("groupId", groupId);
                MapRecord<String, String, String> record = MapRecord.create(STREAM_KEY_SEND, streamData);
                RecordId recordId = redisTemplate.opsForStream().add(record);
                if (recordId != null) recordIds.add(recordId);
            }
            redisTemplate.expire(STREAM_KEY_SEND, Duration.ofDays(MESSAGE_TTL_DAYS));
            sendCount.addAndGet(memberIds.size());
            log.debug("[StreamProducer] 发送群组消息成功: groupId={}, msgId={}, memberCount={}", groupId, msgId, memberIds.size());
            return !recordIds.isEmpty() ? recordIds.get(0) : RecordId.of("0-0");
        } catch (Exception e) {
            log.error("[StreamProducer] 发送群组消息失败: groupId={}, msgId={}, error={}", groupId, msgId, e.getMessage(), e);
            throw new RuntimeException("发送群组消息到Stream失败: groupId=" + groupId + ", msgId=" + msgId, e);
        }
    }

    /**
     * 推送消息（实时推送时调用，写入 PUSH Stream）
     */
    public RecordId pushMessage(String userId, String msgId, String content) {
        try {
            Map<String, String> streamData = buildMessageData(userId, msgId, content, "push");
            MapRecord<String, String, String> record = MapRecord.create(STREAM_KEY_PUSH, streamData);
            RecordId recordId = redisTemplate.opsForStream().add(record);
            redisTemplate.expire(STREAM_KEY_PUSH, Duration.ofDays(MESSAGE_TTL_DAYS));
            pushCount.incrementAndGet();
            log.debug("[StreamProducer] 推送消息成功: userId={}, msgId={}, recordId={}", userId, msgId, recordId);
            return recordId != null ? recordId : RecordId.of("0-0");
        } catch (Exception e) {
            log.error("[StreamProducer] 推送消息失败: userId={}, msgId={}, error={}", userId, msgId, e.getMessage(), e);
            throw new RuntimeException("推送消息到Stream失败: userId=" + userId + ", msgId=" + msgId, e);
        }
    }

    /**
     * 第二十波 im9 端口实现：应用层（ImPushServiceImpl）调用 pushMessage 但从不读返回的
     * RecordId，故端口只暴露 void 入口，本方法逐字委托，异常与日志口径一字未改。
     */
    @Override
    public void pushMessageToStream(String userId, String msgId, String content) {
        pushMessage(userId, msgId, content);
    }

    /**
     * 发送高优先级消息
     */
    public RecordId sendHighPriorityMessage(String userId, String msgId, String content) {
        try {
            Map<String, String> streamData = buildMessageData(userId, msgId, content, "high_priority");
            streamData.put("priority", "true");
            MapRecord<String, String, String> record = MapRecord.create(STREAM_KEY_HIGH_PRIORITY, streamData);
            RecordId recordId = redisTemplate.opsForStream().add(record);
            redisTemplate.expire(STREAM_KEY_HIGH_PRIORITY, Duration.ofDays(1));
            pushCount.incrementAndGet();
            log.debug("[StreamProducer] 发送高优先级消息成功: userId={}, msgId={}, recordId={}", userId, msgId, recordId);
            return recordId != null ? recordId : RecordId.of("0-0");
        } catch (Exception e) {
            log.error("[StreamProducer] 发送高优先级消息失败: userId={}, msgId={}, error={}", userId, msgId, e.getMessage(), e);
            throw new RuntimeException("发送高优先级消息失败: userId=" + userId + ", msgId=" + msgId, e);
        }
    }

    /**
     * 发送离线消息到 Redis Stream
     * <p>
     * 【修复】原先吞掉异常返回假的 RecordId.of("0-0")，
     * 导致 ImPushServiceImpl.fallbackToOffline() 无法感知失败。
     * 现改为抛出 RuntimeException。
     */
    public RecordId sendOfflineMessage(String userId, String msgId, String content, long ttl) {
        try {
            Map<String, String> streamData = buildMessageData(userId, msgId, content, "offline");
            if (ttl > 0) {
                streamData.put("expireTime", String.valueOf(System.currentTimeMillis() + ttl));
            }
            MapRecord<String, String, String> record = MapRecord.create(STREAM_KEY_OFFLINE, streamData);
            RecordId recordId = redisTemplate.opsForStream().add(record);
            redisTemplate.expire(STREAM_KEY_OFFLINE, Duration.ofDays(OFFLINE_TTL_DAYS));
            offlineCount.incrementAndGet();
            log.debug("[StreamProducer] 发送离线消息成功: userId={}, msgId={}, recordId={}, ttl={}", userId, msgId, recordId, ttl);
            return recordId != null ? recordId : RecordId.of("0-0");
        } catch (Exception e) {
            log.error("[StreamProducer] 发送离线消息失败: userId={}, msgId={}, error={}", userId, msgId, e.getMessage(), e);
            // 【修复】不再返回假的 RecordId，抛出异常让调用方感知失败
            throw new RuntimeException("发送离线消息到Stream失败: userId=" + userId + ", msgId=" + msgId, e);
        }
    }

    /**
     * 发送消息到死信队列
     */
    public RecordId sendToDeadLetterQueue(String msgId, String content, String reason, int retryCount) {
        try {
            Map<String, String> dlqData = new HashMap<>();
            dlqData.put("msgId", msgId);
            dlqData.put("content", content);
            dlqData.put("reason", reason);
            dlqData.put("retryCount", String.valueOf(retryCount));
            dlqData.put("createTime", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            dlqData.put("originalData", content);
            MapRecord<String, String, String> record = MapRecord.create(STREAM_KEY_DLQ, dlqData);
            RecordId recordId = redisTemplate.opsForStream().add(record);
            redisTemplate.expire(STREAM_KEY_DLQ, Duration.ofDays(30));
            dlqCount.incrementAndGet();
            log.info("[StreamProducer] 消息移入死信队列: msgId={}, reason={}, retryCount={}", msgId, reason, retryCount);
            return recordId != null ? recordId : RecordId.of("dlq-" + System.currentTimeMillis());
        } catch (Exception e) {
            log.error("[StreamProducer] 发送死信队列失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return RecordId.of("dlq-" + System.currentTimeMillis());
        }
    }

    /**
     * 获取所有Stream状态
     */
    public Map<String, Object> getAllStreamsStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        try {
            StreamOperations<String, Object, Object> streamOps = redisTemplate.opsForStream();
            status.put("sendStream", nullableSize(streamOps, STREAM_KEY_SEND));
            status.put("pushStream", nullableSize(streamOps, STREAM_KEY_PUSH));
            status.put("offlineStream", nullableSize(streamOps, STREAM_KEY_OFFLINE));
            status.put("dlqStream", nullableSize(streamOps, STREAM_KEY_DLQ));
            status.put("totalSent", sendCount.get());
            status.put("totalPushed", pushCount.get());
            status.put("totalOffline", offlineCount.get());
            status.put("totalDlq", dlqCount.get());
        } catch (Exception e) {
            log.error("[StreamProducer] 获取Stream状态失败: {}", e.getMessage());
        }
        return status;
    }

    private long nullableSize(StreamOperations<String, Object, Object> ops, String key) {
        Long len = ops.size(key);
        return len != null ? len : 0;
    }

    public long getStreamLength(String streamName) {
        try {
            Long len = redisTemplate.opsForStream().size(streamName);
            return len != null ? len : 0;
        } catch (Exception e) {
            log.warn("[StreamProducer] 获取Stream长度失败: stream={}, error={}", streamName, e.getMessage());
            return 0;
        }
    }

    public void trimStream(String streamName, long maxLen) {
        try {
            redisTemplate.opsForStream().trim(streamName, maxLen, true);
            log.info("[StreamProducer] Stream已裁剪: stream={}, maxLen={}", streamName, maxLen);
        } catch (Exception e) {
            log.error("[StreamProducer] Stream裁剪失败: stream={}, error={}", streamName, e.getMessage());
        }
    }

    /**
     * 获取用户的离线消息（从 Redis Stream 离线队列中读取）
     * <p>
     * 【2026-08-07 新增】供 ImMessageEndpointServiceImpl.replayOffline() 调用，
     * 解决离线消息补发时只从内存读取、与 Redis Stream 离线队列脱节的问题。
     */
    public List<Map<String, String>> readOfflineMessages(String userId) {
        List<Map<String, String>> result = new ArrayList<>();
        try {
            StreamOperations<String, Object, Object> streamOps = redisTemplate.opsForStream();
            List<MapRecord<String, Object, Object>> records = streamOps.read(
                    StreamOffset.fromStart(STREAM_KEY_OFFLINE));
            if (records == null || records.isEmpty()) return result;
            long now = System.currentTimeMillis();
            for (MapRecord<String, Object, Object> record : records) {
                Map<Object, Object> rawValue = record.getValue();
                if (rawValue == null) continue;
                String msgUserId = Objects.toString(rawValue.get("userId"), "");
                if (!userId.equals(msgUserId)) continue;
                String expireTimeStr = Objects.toString(rawValue.get("expireTime"), "0");
                long expireTime = Long.parseLong(expireTimeStr);
                if (expireTime > 0 && expireTime < now) continue;
                Map<String, String> msgData = new HashMap<>();
                msgData.put("msgId", Objects.toString(rawValue.get("msgId"), ""));
                msgData.put("userId", msgUserId);
                msgData.put("content", Objects.toString(rawValue.get("content"), ""));
                msgData.put("type", Objects.toString(rawValue.get("type"), "offline"));
                msgData.put("timestamp", Objects.toString(rawValue.get("timestamp"), ""));
                msgData.put("recordId", record.getId() != null ? record.getId().getValue() : "");
                result.add(msgData);
            }
            log.debug("[StreamProducer] 读取离线消息: userId={}, count={}", userId, result.size());
        } catch (Exception e) {
            log.error("[StreamProducer] 读取离线消息失败: userId={}, error={}", userId, e.getMessage(), e);
        }
        return result;
    }

    /**
     * 删除指定用户的离线消息（补发成功后调用）
     * <p>
     * 【2026-08-07 新增】补发成功后从 Redis Stream 离线队列中删除对应消息。
     */
    public void removeOfflineMessage(String userId, String msgId) {
        try {
            StreamOperations<String, Object, Object> streamOps = redisTemplate.opsForStream();
            List<MapRecord<String, Object, Object>> records = streamOps.read(
                    StreamOffset.fromStart(STREAM_KEY_OFFLINE));
            if (records == null) return;
            for (MapRecord<String, Object, Object> record : records) {
                Map<Object, Object> rawValue = record.getValue();
                if (rawValue == null) continue;
                if (userId.equals(Objects.toString(rawValue.get("userId"), ""))
                        && msgId.equals(Objects.toString(rawValue.get("msgId"), ""))) {
                    streamOps.delete(STREAM_KEY_OFFLINE, record.getId());
                    break;
                }
            }
        } catch (Exception e) {
            log.warn("[StreamProducer] 删除离线消息失败: userId={}, msgId={}, error={}",
                    userId, msgId, e.getMessage());
        }
    }

    private Map<String, String> buildMessageData(String userId, String msgId, String content, String type) {
        Map<String, String> data = new HashMap<>();
        data.put("msgId", msgId);
        data.put("userId", userId);
        data.put("content", content);
        data.put("type", type);
        data.put("timestamp", String.valueOf(System.currentTimeMillis()));
        data.put("createTime", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        return data;
    }
}