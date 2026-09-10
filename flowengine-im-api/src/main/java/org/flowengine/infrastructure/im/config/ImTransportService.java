package org.flowengine.infrastructure.im.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 20260321-陈伟华-轮询传输服务
 * <p>
 * 20260911：待推送消息改为 Redis List（跨实例可读）；长轮询唤醒走 Pub/Sub。
 * 本机 ConcurrentHashMap 仅作 Redis 不可用时的降级。
 */
@Slf4j
@Service
public class ImTransportService implements MessageListener {

    private static final String QUEUE_PREFIX = "im:poll:q:";
    private static final String WAKE_CHANNEL = "im:poll:wake";
    private static final long QUEUE_TTL_SECONDS = 7L * 24 * 60 * 60;
    private static final long LONG_POLL_MAX_WAIT_MS = 30 * 1000L;
    private static final int MAX_QUEUE_SIZE_PER_USER = 100;

    private final ConcurrentHashMap<String, LinkedBlockingQueue<Map<String, Object>>> pendingMessages = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, LongPollingRequest> longPollingRequests = new ConcurrentHashMap<>();

    private final StringRedisTemplate stringRedisTemplate;
    private final RedisConnectionFactory connectionFactory;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private RedisMessageListenerContainer listenerContainer;
    private ScheduledExecutorService cleanupExecutor;
    private volatile boolean redisOk = true;

    private final AtomicInteger activeLongPollCount = new AtomicInteger(0);
    private final AtomicInteger totalPushCount = new AtomicInteger(0);
    private final AtomicInteger droppedMessageCount = new AtomicInteger(0);

    public ImTransportService(StringRedisTemplate stringRedisTemplate,
                              @Qualifier("lettuceConnectionFactory") RedisConnectionFactory connectionFactory) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.connectionFactory = connectionFactory;
    }

    @PostConstruct
    public void init() {
        cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "im-transport-cleanup");
            t.setDaemon(true);
            return t;
        });
        cleanupExecutor.scheduleAtFixedRate(this::cleanupStaleRequests, 60, 60, TimeUnit.SECONDS);

        try {
            listenerContainer = new RedisMessageListenerContainer();
            listenerContainer.setConnectionFactory(connectionFactory);
            listenerContainer.addMessageListener(this, new ChannelTopic(WAKE_CHANNEL));
            listenerContainer.afterPropertiesSet();
            listenerContainer.start();
            log.info("[Transport] Redis 队列+唤醒通道已启动 channel={}", WAKE_CHANNEL);
        } catch (Exception e) {
            redisOk = false;
            log.warn("[Transport] Redis 唤醒订阅失败，降级本机队列: {}", e.getMessage());
        }
    }

    @PreDestroy
    public void shutdown() {
        if (listenerContainer != null) {
            try {
                listenerContainer.stop();
            } catch (Exception ignored) {
            }
        }
        if (cleanupExecutor != null && !cleanupExecutor.isShutdown()) {
            cleanupExecutor.shutdown();
            try {
                if (!cleanupExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    cleanupExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                cleanupExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String userId = new String(message.getBody(), StandardCharsets.UTF_8);
            LongPollingRequest request = longPollingRequests.get(userId);
            if (request != null) {
                request.latch.countDown();
            }
        } catch (Exception e) {
            log.debug("[Transport] 处理唤醒消息失败: {}", e.getMessage());
        }
    }

    private void cleanupStaleRequests() {
        try {
            long staleThreshold = LONG_POLL_MAX_WAIT_MS + 5000;
            int cleanedCount = 0;
            Iterator<Map.Entry<String, LongPollingRequest>> iterator = longPollingRequests.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<String, LongPollingRequest> entry = iterator.next();
                if (entry.getValue().getElapsedMs() > staleThreshold) {
                    iterator.remove();
                    activeLongPollCount.decrementAndGet();
                    cleanedCount++;
                }
            }
            cleanupEmptyLocalQueues();
            if (cleanedCount > 0) {
                log.debug("[Transport] 清理超时长轮询: {}", cleanedCount);
            }
        } catch (Exception e) {
            log.warn("[Transport] 清理异常: {}", e.getMessage());
        }
    }

    private void cleanupEmptyLocalQueues() {
        Iterator<Map.Entry<String, LinkedBlockingQueue<Map<String, Object>>>> iterator =
                pendingMessages.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, LinkedBlockingQueue<Map<String, Object>>> entry = iterator.next();
            if (entry.getValue().isEmpty()) {
                pendingMessages.remove(entry.getKey(), entry.getValue());
            }
        }
    }

    public void sendToUser(Long userId, Object message) {
        pushMessage(String.valueOf(userId), convertToMap(message));
    }

    private void pushMessage(String userId, Map<String, Object> message) {
        boolean written = writeRedis(userId, message);
        if (!written) {
            writeLocal(userId, message);
        }
        totalPushCount.incrementAndGet();
        wakeWaiters(userId);
    }

    private boolean writeRedis(String userId, Map<String, Object> message) {
        if (!redisOk || stringRedisTemplate == null) {
            return false;
        }
        try {
            String key = QUEUE_PREFIX + userId;
            String json = objectMapper.writeValueAsString(message);
            stringRedisTemplate.opsForList().rightPush(key, json);
            stringRedisTemplate.opsForList().trim(key, -MAX_QUEUE_SIZE_PER_USER, -1);
            stringRedisTemplate.expire(key, QUEUE_TTL_SECONDS, TimeUnit.SECONDS);
            return true;
        } catch (Exception e) {
            redisOk = false;
            log.warn("[Transport] Redis 写入失败，降级本机: userId={}, err={}", userId, e.getMessage());
            return false;
        }
    }

    private void writeLocal(String userId, Map<String, Object> message) {
        LinkedBlockingQueue<Map<String, Object>> queue =
                pendingMessages.computeIfAbsent(userId, k -> new LinkedBlockingQueue<>(MAX_QUEUE_SIZE_PER_USER));
        if (queue.remainingCapacity() == 0) {
            queue.poll();
            droppedMessageCount.incrementAndGet();
        }
        if (!queue.offer(message)) {
            droppedMessageCount.incrementAndGet();
        }
    }

    private void wakeWaiters(String userId) {
        LongPollingRequest local = longPollingRequests.get(userId);
        if (local != null) {
            local.latch.countDown();
        }
        if (redisOk && stringRedisTemplate != null) {
            try {
                stringRedisTemplate.convertAndSend(WAKE_CHANNEL, userId);
            } catch (Exception e) {
                log.debug("[Transport] 唤醒发布失败: {}", e.getMessage());
            }
        }
    }

    private List<Map<String, Object>> drain(String userId) {
        List<Map<String, Object>> fromRedis = drainRedis(userId);
        if (!fromRedis.isEmpty()) {
            return fromRedis;
        }
        return drainLocal(userId);
    }

    private List<Map<String, Object>> drainRedis(String userId) {
        if (!redisOk || stringRedisTemplate == null) {
            return List.of();
        }
        try {
            String key = QUEUE_PREFIX + userId;
            List<Map<String, Object>> out = new ArrayList<>();
            for (int i = 0; i < MAX_QUEUE_SIZE_PER_USER; i++) {
                String json = stringRedisTemplate.opsForList().leftPop(key);
                if (json == null || json.isBlank()) {
                    break;
                }
                try {
                    out.add(objectMapper.readValue(json, new TypeReference<>() {}));
                } catch (Exception parseEx) {
                    log.warn("[Transport] 消息反序列化失败，跳过: {}", parseEx.getMessage());
                }
            }
            return out;
        } catch (Exception e) {
            redisOk = false;
            log.warn("[Transport] Redis 读取失败: {}", e.getMessage());
            return List.of();
        }
    }

    private List<Map<String, Object>> drainLocal(String userId) {
        LinkedBlockingQueue<Map<String, Object>> queue = pendingMessages.get(userId);
        if (queue == null || queue.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> messages = new ArrayList<>();
        queue.drainTo(messages);
        return messages;
    }

    @Deprecated
    public void sendToGroup(String groupId, Object message) {
        log.warn("[Transport] sendToGroup 已废弃: groupId={}", groupId);
    }

    @Deprecated
    public void pushMessageToGroup(String groupId, Map<String, Object> message) {
        log.warn("[Transport] pushMessageToGroup 已废弃: groupId={}", groupId);
    }

    public void pushMessageToMembers(List<String> memberIds, Map<String, Object> message, String excludeUserId) {
        if (memberIds == null || memberIds.isEmpty() || message == null) {
            return;
        }
        for (String memberId : memberIds) {
            if (memberId == null || memberId.isBlank()) continue;
            if (excludeUserId != null && excludeUserId.equals(memberId)) continue;
            pushMessage(memberId, message);
        }
    }

    public List<Map<String, Object>> longPoll(String userId, String lastMessageId) {
        String userIdStr = String.valueOf(userId);
        activeLongPollCount.incrementAndGet();
        try {
            List<Map<String, Object>> existing = drain(userIdStr);
            if (!existing.isEmpty()) {
                return existing;
            }

            LongPollingRequest request = new LongPollingRequest(userIdStr);
            longPollingRequests.put(userIdStr, request);
            try {
                request.latch.await(LONG_POLL_MAX_WAIT_MS, TimeUnit.MILLISECONDS);
                return drain(userIdStr);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return List.of();
            } finally {
                longPollingRequests.remove(userIdStr);
            }
        } finally {
            activeLongPollCount.decrementAndGet();
        }
    }

    public List<Map<String, Object>> poll(String userId, String lastMessageId) {
        return drain(String.valueOf(userId));
    }

    public int getActiveLongPollCount() {
        return activeLongPollCount.get();
    }

    public int getWaitingUserCount() {
        return longPollingRequests.size();
    }

    public boolean hasUnreadPollMessages(String userId) {
        return getUserPendingCount(userId) > 0;
    }

    public Map<String, Object> getStats() {
        return Map.of(
                "activeLongPoll", getActiveLongPollCount(),
                "waitingUsers", getWaitingUserCount(),
                "totalPushCount", totalPushCount.get(),
                "droppedMessageCount", droppedMessageCount.get(),
                "pendingQueuesLocal", pendingMessages.size(),
                "redisOk", redisOk,
                "storage", redisOk ? "redis" : "local-fallback"
        );
    }

    private static class LongPollingRequest {
        final String userId;
        final CountDownLatch latch;
        final long startTime;

        LongPollingRequest(String userId) {
            this.userId = userId;
            this.latch = new CountDownLatch(1);
            this.startTime = System.currentTimeMillis();
        }

        long getElapsedMs() {
            return System.currentTimeMillis() - startTime;
        }
    }

    public void pushToLongPolling(String userId, Map<String, Object> message) {
        pushMessage(userId, message);
    }

    public void pushMessage(String userId, Object message) {
        pushMessage(userId, convertToMap(message));
    }

    private Map<String, Object> convertToMap(Object message) {
        if (message instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) message;
            return map;
        }
        return Map.of("message", String.valueOf(message));
    }

    public void clearUserMessages(String userId) {
        String userIdStr = String.valueOf(userId);
        pendingMessages.remove(userIdStr);
        if (redisOk && stringRedisTemplate != null) {
            try {
                stringRedisTemplate.delete(QUEUE_PREFIX + userIdStr);
            } catch (Exception e) {
                log.debug("[Transport] 清空 Redis 队列失败: {}", e.getMessage());
            }
        }
    }

    public int getUserPendingCount(String userId) {
        String userIdStr = String.valueOf(userId);
        if (redisOk && stringRedisTemplate != null) {
            try {
                Long len = stringRedisTemplate.opsForList().size(QUEUE_PREFIX + userIdStr);
                if (len != null && len > 0) {
                    return len.intValue();
                }
            } catch (Exception ignored) {
            }
        }
        LinkedBlockingQueue<Map<String, Object>> queue = pendingMessages.get(userIdStr);
        return queue != null ? queue.size() : 0;
    }
}
