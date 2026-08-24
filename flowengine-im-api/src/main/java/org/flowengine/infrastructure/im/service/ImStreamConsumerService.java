package org.flowengine.infrastructure.im.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.infrastructure.im.config.ImRedisStreamConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Redis Stream Message Consumer Service
 *
 * <p><b>Redis 版本要求：5.0+</b>，否则 XREADGROUP/XADD 不可用，开启 stream-enabled 会持续报错。
 *
 * @author 陈伟华
 * @note 20260401-ChenWeihua-Add, Redis Stream message consumer service
 * @note 20260807-补充 Redis 5.0+ 版本要求注释；当前是死代码（无外部引用），升级 Redis 后再清理
 */
@Service
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
public class ImStreamConsumerService {
    private static final Logger log = LoggerFactory.getLogger(ImStreamConsumerService.class);

    private final RedisTemplate<String, String> streamTemplate;
    private final ObjectMapper objectMapper;
    private final Executor consumerExecutor;

    // Max retry count
    private static final int MAX_RETRY = 3;

    public ImStreamConsumerService(
            @Qualifier("imStreamTemplate") RedisTemplate<String, String> streamTemplate) {
        this.streamTemplate = streamTemplate;
        this.objectMapper = new ObjectMapper();
        this.consumerExecutor = Executors.newVirtualThreadPerTaskExecutor();
    }

    // ==================== Message Acknowledge ====================

    /**
     * Acknowledge message
     */
    public void acknowledgeMessage(String streamKey, String messageId) {
        try {
            streamTemplate.opsForStream().acknowledge(streamKey, ImRedisStreamConfig.GROUP_MSG_SEND, messageId);
            log.debug("[IM-Stream] Ack message: stream={}, id={}", streamKey, messageId);
        } catch (Exception e) {
            log.error("[IM-Stream] Ack message failed: stream={}, id={}, error={}",
                    streamKey, messageId, e.getMessage());
        }
    }

    // ==================== Message Poll ====================

    /**
     * Poll messages from stream
     */
    public List<Map<String, String>> pollMessages(String streamKey, String groupName,
                                                  String consumerName, int count) {
        try {
            StreamOperations<String, String, String> ops = streamTemplate.opsForStream();
            List<MapRecord<String, String, String>> records = ops.read(
                    Consumer.from(groupName, consumerName),
                    StreamReadOptions.empty().count(count).block(Duration.ofSeconds(3)),
                    StreamOffset.create(streamKey, ReadOffset.lastConsumed())
            );

            if (records == null || records.isEmpty()) {
                return List.of();
            }

            List<Map<String, String>> result = new ArrayList<>();
            for (MapRecord<String, String, String> record : records) {
                Map<String, String> message = new HashMap<>(record.getValue());
                message.put("_recordId", record.getId().getValue());
                result.add(message);
            }
            return result;

        } catch (Exception e) {
            log.error("[IM-Stream] Poll messages failed: stream={}, error={}", streamKey, e.getMessage());
            return List.of();
        }
    }

    /**
     * Manual acknowledge messages
     */
    public void manualAcknowledge(String streamKey, String groupName, String... messageIds) {
        try {
            streamTemplate.opsForStream().acknowledge(streamKey, groupName, messageIds);
            log.debug("[IM-Stream] Manual ack: stream={}, count={}", streamKey, messageIds.length);
        } catch (Exception e) {
            log.error("[IM-Stream] Manual ack failed: stream={}, error={}", streamKey, e.getMessage());
        }
    }

    // ==================== Consumer Info ====================

    /**
     * Get consumer info
     */
    public List<Map<String, Object>> getConsumerInfo(String streamKey, String groupName) {
        try {
            return List.of(Map.<String, Object>of(
                    "streamKey", streamKey,
                    "groupName", groupName,
                    "message", "Consumer info not available"
            ));
        } catch (Exception e) {
            log.error("[IM-Stream] Get consumer info failed: stream={}, error={}", streamKey, e.getMessage());
            return List.of();
        }
    }

    /**
     * Get pending message count
     */
    public long getPendingMessageCount(String streamKey, String groupName) {
        try {
            Long length = streamTemplate.opsForStream().size(streamKey);
            return length != null ? length : 0;
        } catch (Exception e) {
            log.warn("[IM-Stream] Get pending count failed: stream={}, error={}", streamKey, e.getMessage());
            return 0;
        }
    }
}