package org.flowengine.infrastructure.im.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.config.ImPushBackPressureService;
import org.flowengine.infrastructure.im.config.ImPushMetricsService;
import org.flowengine.infrastructure.im.config.ImWebSocketMetrics;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * FlowEngine IM 遗留 Redis Pub/Sub + Stream 推送服务。
 * <p>
 * <b>20260911-收敛</b>：与业务主路径脱节——主发信请使用
 * {@code org.flowengine.application.im.service.ImPushService}
 * → {@code ImRealtimePushService}（WS/SSE/Polling + 集群桥）。
 * 本类默认不装配（需显式 {@code flowengine.im.legacy-pubsub-push-enabled=true}），
 * 且依赖 Redis Stream（生产 Redis 3.2 通常不可用）。
 *
 * @author ChenWeihua
 * @since 2026-08-07
 * @deprecated 使用 application 层 {@code ImPushService} / {@code ImRealtimePushService}
 */
@Deprecated(since = "2026-09-11", forRemoval = true)
@Service
@RequiredArgsConstructor
@Slf4j
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
        prefix = "flowengine.im",
        name = "legacy-pubsub-push-enabled",
        havingValue = "true")
public class ImPushService {

    private final StringRedisTemplate stringRedisTemplate;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;
    private final ImPushMetricsService pushMetrics;
    private final ImPushBackPressureService backPressureService;
    private final ImWebSocketMetrics webSocketMetrics;

    // ==================== Channel 常量 ====================

    /** 用户私有频道前缀 */
    private static final String USER_CHANNEL_PREFIX = "im:channel:user:";

    /** 群组频道前缀 */
    private static final String GROUP_CHANNEL_PREFIX = "im:channel:group:";

    /** 广播频道 */
    private static final String BROADCAST_CHANNEL = "im:channel:broadcast";

    // ==================== Stream 常量 ====================

    /** 离线消息Stream Key */
    private static final String OFFLINE_STREAM_KEY = "im:stream:offline";

    /** 离线消息消费者组 */
    private static final String OFFLINE_CONSUMER_GROUP = "im:consumer:offline";

    // ==================== 配置常量 ====================

    /** 默认推送超时时间(毫秒) */
    private static final long DEFAULT_PUSH_TIMEOUT_MS = 3000;

    /** 最大重试次数 */
    private static final int MAX_RETRY_COUNT = 3;

    /** 重试间隔(毫秒) */
    private static final long RETRY_INTERVAL_MS = 100;

    /** 离线消息默认TTL(天) */
    private static final int OFFLINE_MESSAGE_TTL_DAYS = 7;

    /** 在线状态缓存Key */
    private static final String ONLINE_KEY_PREFIX = "im:online:";

    /** 在线状态TTL(秒) */
    private static final int ONLINE_TTL_SECONDS = 60;

    // ==================== Lua脚本 ====================

    /** 发布消息并返回接收者数量 */
    private static final String PUBLISH_SCRIPT = """
        local channel = KEYS[1]
        local message = ARGV[1]
        local subscribers = redis.call('PUBSUB', 'NUMSUB', channel)[2]
        if subscribers == 0 then
            return 0
        end
        redis.call('PUBLISH', channel, message)
        return subscribers
        """;

    /**
     * 推送消息给单个用户
     *
     * @param userId  用户ID
     * @param message 消息体
     * @return 推送结果
     */
    public PushResult pushToUser(String userId, ImPushMessage message) {
        long startTime = System.currentTimeMillis();
        pushMetrics.incrementPending();

        try {
            // 1. 检查背压
            if (!backPressureService.canPushAndIncrement(userId, 1)) {
                log.warn("[ImPush] 背压限制，用户: {}，跳过推送", userId);
                pushMetrics.recordPushReject();
                return PushResult.rejected("系统负载过高，推送被拒绝");
            }

            // 2. 检查用户在线状态
            boolean isOnline = isUserOnline(userId);

            if (isOnline) {
                // 3. 在线用户：通过Redis Pub/Sub推送
                return pushOnlineUser(userId, message, startTime);
            } else {
                // 4. 离线用户：存入Redis Stream
                return pushOfflineUser(userId, message, startTime);
            }

        } catch (Exception e) {
            log.error("[ImPush] 推送异常，用户: {}，错误: {}", userId, e.getMessage(), e);
            pushMetrics.recordPushFail(e);
            return PushResult.failed(e.getMessage());
        } finally {
            backPressureService.onPushComplete(userId, 1);
        }
    }

    /**
     * 在线用户推送
     */
    private PushResult pushOnlineUser(String userId, ImPushMessage message, long startTime) {
        String channel = USER_CHANNEL_PREFIX + userId;
        String jsonMessage = toJson(message);

        try {
            // 使用Lua脚本原子发布
            DefaultRedisScript<Long> script = new DefaultRedisScript<>(PUBLISH_SCRIPT, Long.class);
            Long subscriberCount = stringRedisTemplate.execute(script,
                Collections.singletonList(channel), jsonMessage);

            long latency = System.currentTimeMillis() - startTime;

            if (subscriberCount != null && subscriberCount > 0) {
                // 记录指标
                pushMetrics.recordPushSuccess(latency);
                webSocketMetrics.onPushSuccess(userId);
                log.debug("[ImPush] 在线推送成功，用户: {}，频道: {}，延迟: {}ms",
                    userId, channel, latency);
                return PushResult.success(subscriberCount.intValue(), latency);
            } else {
                // 没有订阅者，可能连接已断开，降级到离线存储
                log.debug("[ImPush] 无订阅者，降级到离线存储，用户: {}", userId);
                return pushOfflineUser(userId, message, startTime);
            }

        } catch (Exception e) {
            // 推送失败，降级到离线存储
            log.warn("[ImPush] 在线推送失败，降级到离线存储，用户: {}，错误: {}",
                userId, e.getMessage());
            return pushOfflineUserWithRetry(userId, message, startTime, MAX_RETRY_COUNT);
        }
    }

    /**
     * 离线用户消息存储
     */
    private PushResult pushOfflineUser(String userId, ImPushMessage message, long startTime) {
        try {
            // 存入Redis Stream
            Map<String, String> streamData = new HashMap<>();
            streamData.put("msgId", message.getMsgId());
            streamData.put("userId", userId);
            streamData.put("content", message.getContent());
            streamData.put("contentType", String.valueOf(message.getContentType()));
            streamData.put("timestamp", String.valueOf(message.getTimestamp()));
            streamData.put("fromUserId", message.getFromUserId() != null ? message.getFromUserId() : "");
            streamData.put("extra", toJson(message.getExtra()));

            // 使用 MapRecord 包装消息
            MapRecord<String, String, String> record = MapRecord.create(OFFLINE_STREAM_KEY, streamData);
            RecordId recordId = stringRedisTemplate.opsForStream().add(record);

            // 设置消息TTL
            stringRedisTemplate.expire(OFFLINE_STREAM_KEY, Duration.ofDays(OFFLINE_MESSAGE_TTL_DAYS));

            long latency = System.currentTimeMillis() - startTime;
            pushMetrics.recordPushSuccess(latency);
            log.debug("[ImPush] 离线消息存储成功，用户: {}，RecordId: {}，延迟: {}ms",
                userId, recordId, latency);

            return PushResult.offline(recordId != null ? recordId.getValue() : "unknown", latency);

        } catch (Exception e) {
            // 【2026-08-07 临时】Redis < 5.0 不支持 Stream 时降级为 debug 级别，避免日志风暴。
            //   升级 Redis 5.0+ 后此判断可移除。判断条件：异常消息包含 "unknown command"（Redis 服务端拒绝 Stream 命令）
            String msg = e.getMessage();
            if (msg != null && msg.contains("unknown command")) {
                log.debug("[ImPush] 离线消息存储跳过（Redis 不支持 Stream）: userId={}, reason={}", userId, msg);
            } else {
                log.error("[ImPush] 离线消息存储失败，用户: {}，错误: {}", userId, e.getMessage(), e);
            }
            pushMetrics.recordPushFail(e);
            return PushResult.failed("离线消息存储失败: " + e.getMessage());
        }
    }

    /**
     * 离线用户推送（带重试）
     */
    private PushResult pushOfflineUserWithRetry(String userId, ImPushMessage message,
                                                long startTime, int retriesLeft) {
        if (retriesLeft <= 0) {
            // 重试耗尽，标记为失败
            log.warn("[ImPush] 重试耗尽，消息将稍后重试，用户: {}", userId);
            return PushResult.degraded("推送降级，消息稍后重试");
        }

        try {
            TimeUnit.MILLISECONDS.sleep(RETRY_INTERVAL_MS);
            pushMetrics.recordPushRetry();
            return pushOfflineUser(userId, message, startTime);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return PushResult.failed("推送被中断");
        }
    }

    /**
     * 推送消息给群组
     *
     * @param groupId     群组ID
     * @param message     消息体
     * @param memberIds   群成员ID列表
     * @return 推送结果
     */
    public PushResult pushToGroup(String groupId, ImPushMessage message, List<String> memberIds) {
        long startTime = System.currentTimeMillis();
        int totalCount = memberIds != null ? memberIds.size() : 0;

        if (totalCount == 0) {
            return PushResult.success(0, 0);
        }

        pushMetrics.incrementPending(totalCount);

        // 批量检查背压
        if (!backPressureService.canPushAndIncrement("group:" + groupId, totalCount)) {
            log.warn("[ImPush] 群组背压限制，群组: {}，跳过推送", groupId);
            pushMetrics.recordPushReject();
            return PushResult.rejected("系统负载过高，群组推送被拒绝");
        }

        try {
            // 发布到群组频道
            String groupChannel = GROUP_CHANNEL_PREFIX + groupId;
            String jsonMessage = toJson(message);

            DefaultRedisScript<Long> script = new DefaultRedisScript<>(PUBLISH_SCRIPT, Long.class);
            Long subscriberCount = stringRedisTemplate.execute(script,
                Collections.singletonList(groupChannel), jsonMessage);

            long latency = System.currentTimeMillis() - startTime;

            // 统计在线/离线推送
            int onlineCount = subscriberCount != null ? subscriberCount.intValue() : 0;
            int offlineCount = totalCount - onlineCount;

            if (onlineCount > 0) {
                pushMetrics.recordBatchPushSuccess(onlineCount, latency);
            }

            // 离线成员存入Stream
            if (offlineCount > 0 && memberIds != null) {
                storeOfflineGroupMessages(memberIds, message);
            }

            log.debug("[ImPush] 群组推送完成，群组: {}，在线: {}，离线: {}，延迟: {}ms",
                groupId, onlineCount, offlineCount, latency);

            return PushResult.success(totalCount, latency);

        } catch (Exception e) {
            log.error("[ImPush] 群组推送异常，群组: {}，错误: {}", groupId, e.getMessage(), e);
            pushMetrics.recordBatchPushFail(totalCount, e);
            return PushResult.failed("群组推送失败: " + e.getMessage());
        } finally {
            backPressureService.onPushComplete("group:" + groupId, totalCount);
        }
    }

    /**
     * 存储群组成员的离线消息
     */
    private void storeOfflineGroupMessages(List<String> memberIds, ImPushMessage message) {
        try {
            for (String userId : memberIds) {
                Map<String, String> streamData = new HashMap<>();
                streamData.put("msgId", message.getMsgId());
                streamData.put("userId", userId);
                streamData.put("content", message.getContent());
                streamData.put("contentType", String.valueOf(message.getContentType()));
                streamData.put("timestamp", String.valueOf(message.getTimestamp()));
                streamData.put("fromUserId", message.getFromUserId() != null ? message.getFromUserId() : "");
                streamData.put("groupId", message.getGroupId() != null ? message.getGroupId() : "");
                streamData.put("extra", toJson(message.getExtra()));
                stringRedisTemplate.opsForStream().add(OFFLINE_STREAM_KEY, streamData);
            }
            log.debug("[ImPush] 群组离线消息批量存储，数量: {}", memberIds.size());

        } catch (Exception e) {
            // 【2026-08-07 临时】Redis < 5.0 不支持 Stream 时降级为 debug 级别，避免日志风暴。
            String msg = e.getMessage();
            if (msg != null && msg.contains("unknown command")) {
                log.debug("[ImPush] 群组离线消息存储跳过（Redis 不支持 Stream）: reason={}", msg);
            } else {
                log.error("[ImPush] 群组离线消息存储失败: {}", e.getMessage(), e);
            }
        }
    }

    /**
     * 广播消息给所有在线用户
     *
     * @param message 消息体
     * @return 推送结果
     */
    public PushResult broadcast(ImPushMessage message) {
        long startTime = System.currentTimeMillis();

        try {
            String jsonMessage = toJson(message);

            // 使用广播频道
            DefaultRedisScript<Long> script = new DefaultRedisScript<>(PUBLISH_SCRIPT, Long.class);
            Long subscriberCount = stringRedisTemplate.execute(script,
                Collections.singletonList(BROADCAST_CHANNEL), jsonMessage);

            long latency = System.currentTimeMillis() - startTime;
            int count = subscriberCount != null ? subscriberCount.intValue() : 0;

            if (count > 0) {
                pushMetrics.recordBatchPushSuccess(count, latency);
            }

            log.info("[ImPush] 广播消息完成，订阅者: {}，延迟: {}ms", count, latency);
            return PushResult.success(count, latency);

        } catch (Exception e) {
            log.error("[ImPush] 广播消息失败: {}", e.getMessage(), e);
            pushMetrics.recordPushFail(e);
            return PushResult.failed("广播失败: " + e.getMessage());
        }
    }

    /**
     * 异步推送消息给单个用户
     *
     * @param userId  用户ID
     * @param message 消息体
     * @return CompletableFuture
     */
    public CompletableFuture<PushResult> pushToUserAsync(String userId, ImPushMessage message) {
        return CompletableFuture.supplyAsync(() -> pushToUser(userId, message));
    }

    /**
     * 批量推送消息给多个用户
     *
     * @param userIds 用户ID列表
     * @param message 消息体
     * @return 批量推送结果
     */
    public List<PushResult> batchPushToUsers(List<String> userIds, ImPushMessage message) {
        long startTime = System.currentTimeMillis();

        List<PushResult> results = new ArrayList<>();
        List<String> offlineUsers = new ArrayList<>();

        // 在线用户直接推送
        for (String userId : userIds) {
            if (isUserOnline(userId)) {
                results.add(pushToUser(userId, message));
            } else {
                offlineUsers.add(userId);
            }
        }

        // 离线用户批量存储
        if (!offlineUsers.isEmpty()) {
            ImPushMessage offlineMsg = ImPushMessage.builder()
                .msgId(message.getMsgId() != null ? message.getMsgId() : UUID.randomUUID().toString())
                .fromUserId(message.getFromUserId())
                .content(message.getContent())
                .contentType(message.getContentType())
                .timestamp(System.currentTimeMillis())
                .extra(message.getExtra())
                .build();

            storeOfflineGroupMessages(offlineUsers, offlineMsg);
            results.add(PushResult.offline(offlineUsers.size() + " offline messages stored",
                System.currentTimeMillis() - startTime));
        }

        return results;
    }

    /**
     * 检查用户是否在线
     *
     * @param userId 用户ID
     * @return true-在线，false-离线
     */
    public boolean isUserOnline(String userId) {
        try {
            // 使用Redis判断在线状态
            String onlineKey = ONLINE_KEY_PREFIX + userId;
            Boolean exists = stringRedisTemplate.hasKey(onlineKey);
            return Boolean.TRUE.equals(exists);
        } catch (Exception e) {
            log.warn("[ImPush] 在线状态检查失败，用户: {}，错误: {}", userId, e.getMessage());
            // 网络异常时保守返回false
            return false;
        }
    }

    /**
     * 标记用户上线
     */
    public void markUserOnline(String userId) {
        try {
            String onlineKey = ONLINE_KEY_PREFIX + userId;
            stringRedisTemplate.opsForValue().set(onlineKey, "1",
                Duration.ofSeconds(ONLINE_TTL_SECONDS));
            log.debug("[ImPush] 用户上线标记，用户: {}", userId);
        } catch (Exception e) {
            log.warn("[ImPush] 用户上线标记失败，用户: {}，错误: {}", userId, e.getMessage());
        }
    }

    /**
     * 标记用户离线
     */
    public void markUserOffline(String userId) {
        try {
            String onlineKey = ONLINE_KEY_PREFIX + userId;
            stringRedisTemplate.delete(onlineKey);
            log.debug("[ImPush] 用户下线标记，用户: {}", userId);
        } catch (Exception e) {
            log.warn("[ImPush] 用户下线标记失败，用户: {}，错误: {}", userId, e.getMessage());
        }
    }

    /**
     * 获取推送统计信息
     */
    public Map<String, Object> getPushStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("currentPending", pushMetrics.getCurrentPending());
        stats.put("peakPending", pushMetrics.getPeakPending());
        stats.put("backlogDurationMs", pushMetrics.getBacklogDuration());
        stats.put("latencySnapshot", pushMetrics.getLatencySnapshot());
        stats.put("backPressureStats", backPressureService.getStats());
        return stats;
    }

    // ==================== 工具方法 ====================

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.error("[ImPush] JSON序列化失败: {}", e.getMessage());
            throw new RuntimeException("JSON序列化失败", e);
        }
    }

    // ==================== 内部类 ====================

    /**
     * 推送消息体
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ImPushMessage {
        /** 消息ID */
        private String msgId;

        /** 发送者用户ID */
        private String fromUserId;

        /** 消息内容 */
        private String content;

        /** 消息内容类型: 1-文本 2-图片 3-语音 4-视频 5-文件 9-自定义 */
        private Integer contentType;

        /** 时间戳(毫秒) */
        private Long timestamp;

        /** 群组ID(群组消息时) */
        private String groupId;

        /** 扩展字段 */
        private Map<String, Object> extra;
    }

    /**
     * 推送结果
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class PushResult {
        /** 是否成功 */
        private boolean success;

        /** 推送类型: online/offline/failed/rejected/degraded */
        private String type;

        /** 接收者数量 */
        private int receiverCount;

        /** 推送延迟(毫秒) */
        private long latencyMs;

        /** 错误信息或附加信息 */
        private String message;

        public static PushResult success(int receiverCount, long latencyMs) {
            return PushResult.builder()
                .success(true)
                .type("online")
                .receiverCount(receiverCount)
                .latencyMs(latencyMs)
                .message("推送成功")
                .build();
        }

        public static PushResult offline(String recordId, long latencyMs) {
            return PushResult.builder()
                .success(true)
                .type("offline")
                .receiverCount(0)
                .latencyMs(latencyMs)
                .message("离线消息已存储: " + recordId)
                .build();
        }

        public static PushResult failed(String errorMessage) {
            return PushResult.builder()
                .success(false)
                .type("failed")
                .receiverCount(0)
                .latencyMs(0)
                .message(errorMessage)
                .build();
        }

        public static PushResult rejected(String reason) {
            return PushResult.builder()
                .success(false)
                .type("rejected")
                .receiverCount(0)
                .latencyMs(0)
                .message(reason)
                .build();
        }

        public static PushResult degraded(String reason) {
            return PushResult.builder()
                .success(false)
                .type("degraded")
                .receiverCount(0)
                .latencyMs(0)
                .message(reason)
                .build();
        }
    }
}
