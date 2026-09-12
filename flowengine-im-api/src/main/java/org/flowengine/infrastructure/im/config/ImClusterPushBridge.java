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
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;

/**
 * 20260911-新增：多实例推送桥。
 * <p>
 * 本机 WS/SSE 会话在 JVM 内存，A 实例无法直推连在 B 上的用户。
 * 本桥做两件事：
 * <ul>
 *   <li>presence：连接时写 {@code im:presence:{userId}=instanceId}，断连删除；</li>
 *   <li>Pub/Sub：本机未命中且 presence 在别的实例时，发到 {@code im:cluster:push}，对端只做本机投递。</li>
 * </ul>
 */
@Slf4j
@Component
public class ImClusterPushBridge implements MessageListener {

    public static final String CLUSTER_CHANNEL = "im:cluster:push";
    private static final String PRESENCE_PREFIX = "im:presence:";
    private static final long PRESENCE_TTL_SECONDS = 120L;

    private final StringRedisTemplate stringRedisTemplate;
    private final RedisConnectionFactory connectionFactory;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final String instanceId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    private final AtomicLong published = new AtomicLong();
    private final AtomicLong received = new AtomicLong();
    private final AtomicLong localHits = new AtomicLong();

    private RedisMessageListenerContainer listenerContainer;
    private volatile BiConsumer<String, Map<String, Object>> localDeliverer;

    public ImClusterPushBridge(StringRedisTemplate stringRedisTemplate,
                               @Qualifier("lettuceConnectionFactory") RedisConnectionFactory connectionFactory) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.connectionFactory = connectionFactory;
    }

    /** 由 RealtimePush 注入：仅本机 WS/SSE/Polling，禁止再发集群（防环）。 */
    public void setLocalDeliverer(BiConsumer<String, Map<String, Object>> localDeliverer) {
        this.localDeliverer = localDeliverer;
    }

    @PostConstruct
    public void start() {
        try {
            listenerContainer = new RedisMessageListenerContainer();
            listenerContainer.setConnectionFactory(connectionFactory);
            listenerContainer.addMessageListener(this, new ChannelTopic(CLUSTER_CHANNEL));
            listenerContainer.afterPropertiesSet();
            listenerContainer.start();
            log.info("[IM-Cluster] 推送桥已启动 instanceId={}", instanceId);
        } catch (Exception e) {
            log.error("[IM-Cluster] 推送桥启动失败（单机仍可用）: {}", e.getMessage());
        }
    }

    @PreDestroy
    public void stop() {
        if (listenerContainer != null) {
            try {
                listenerContainer.stop();
            } catch (Exception ignored) {
            }
        }
    }

    public String getInstanceId() {
        return instanceId;
    }

    public void markOnline(String userId) {
        if (userId == null || userId.isBlank()) return;
        try {
            stringRedisTemplate.opsForValue().set(PRESENCE_PREFIX + userId, instanceId, PRESENCE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.debug("[IM-Cluster] presence 写入失败: userId={}, err={}", userId, e.getMessage());
        }
    }

    public void markOffline(String userId) {
        if (userId == null || userId.isBlank()) return;
        try {
            String key = PRESENCE_PREFIX + userId;
            String current = stringRedisTemplate.opsForValue().get(key);
            if (instanceId.equals(current)) {
                stringRedisTemplate.delete(key);
            }
        } catch (Exception e) {
            log.debug("[IM-Cluster] presence 删除失败: userId={}, err={}", userId, e.getMessage());
        }
    }

    public void refreshPresence(String userId) {
        markOnline(userId);
    }

    /** @return 他机 presence 的 instanceId；本机或无则 null */
    public String remoteInstanceOf(String userId) {
        if (userId == null || userId.isBlank()) return null;
        try {
            String owner = stringRedisTemplate.opsForValue().get(PRESENCE_PREFIX + userId);
            if (owner == null || owner.isBlank() || instanceId.equals(owner)) {
                return null;
            }
            return owner;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 本机未命中时：若用户在他机，发布集群消息（尽力实时）。
     *
     * @return true=已发布到他机通道（<b>不代表</b>对端已投递成功；调用方仍应写离线兜底）
     */
    public boolean publishToRemoteIfPresent(String userId, Map<String, Object> message) {
        String remote = remoteInstanceOf(userId);
        if (remote == null) {
            return false;
        }
        try {
            Map<String, Object> envelope = Map.of(
                    "origin", instanceId,
                    "userId", userId,
                    "payload", message
            );
            stringRedisTemplate.convertAndSend(CLUSTER_CHANNEL, objectMapper.writeValueAsString(envelope));
            published.incrementAndGet();
            log.debug("[IM-Cluster] 转发他机: userId={}, remote={}, origin={}", userId, remote, instanceId);
            return true;
        } catch (Exception e) {
            log.warn("[IM-Cluster] 集群发布失败: userId={}, err={}", userId, e.getMessage());
            return false;
        }
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String body = new String(message.getBody(), StandardCharsets.UTF_8);
            Map<String, Object> envelope = objectMapper.readValue(body, new TypeReference<>() {});
            String origin = String.valueOf(envelope.getOrDefault("origin", ""));
            if (instanceId.equals(origin)) {
                return;
            }
            String userId = String.valueOf(envelope.getOrDefault("userId", ""));
            Object payloadObj = envelope.get("payload");
            if (userId.isBlank() || !(payloadObj instanceof Map<?, ?> raw)) {
                return;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = (Map<String, Object>) raw;
            received.incrementAndGet();
            BiConsumer<String, Map<String, Object>> deliverer = this.localDeliverer;
            if (deliverer != null) {
                deliverer.accept(userId, payload);
                localHits.incrementAndGet();
            }
        } catch (Exception e) {
            log.warn("[IM-Cluster] 处理集群消息失败: {}", e.getMessage());
        }
    }

    public Map<String, Object> getStats() {
        return Map.of(
                "instanceId", instanceId,
                "published", published.get(),
                "received", received.get(),
                "localHits", localHits.get(),
                "channel", CLUSTER_CHANNEL
        );
    }
}
