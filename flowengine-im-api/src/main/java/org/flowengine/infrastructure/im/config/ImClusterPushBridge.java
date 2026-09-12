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
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/**
 * 多实例推送桥。
 * <p>
 * <ul>
 *   <li>presence：{@code im:presence:s:{userId}} 为 Redis Set（多实例多端）；兼容旧 String {@code im:presence:{userId}}</li>
 *   <li>Pub/Sub：本机未命中且他机有 presence 时发 {@code im:cluster:push}；对端仅本机投递（无会话则空操作）</li>
 * </ul>
 */
@Slf4j
@Component
public class ImClusterPushBridge implements MessageListener {

    public static final String CLUSTER_CHANNEL = "im:cluster:push";
    /** 多实例 Set presence */
    private static final String PRESENCE_SET_PREFIX = "im:presence:s:";
    /** 旧版单值 String presence（TTL 内兼容读） */
    private static final String PRESENCE_LEGACY_PREFIX = "im:presence:";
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
            log.info("[IM-Cluster] 推送桥已启动 instanceId={} presence=Set", instanceId);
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
            String key = PRESENCE_SET_PREFIX + userId;
            stringRedisTemplate.opsForSet().add(key, instanceId);
            stringRedisTemplate.expire(key, PRESENCE_TTL_SECONDS, TimeUnit.SECONDS);
            // 清掉旧 String，避免路由只认 last-writer
            stringRedisTemplate.delete(PRESENCE_LEGACY_PREFIX + userId);
        } catch (Exception e) {
            log.debug("[IM-Cluster] presence 写入失败: userId={}, err={}", userId, e.getMessage());
        }
    }

    public void markOffline(String userId) {
        if (userId == null || userId.isBlank()) return;
        try {
            String key = PRESENCE_SET_PREFIX + userId;
            stringRedisTemplate.opsForSet().remove(key, instanceId);
            Long card = stringRedisTemplate.opsForSet().size(key);
            if (card == null || card <= 0) {
                stringRedisTemplate.delete(key);
            }
            // 仅当 legacy 值是本机时删除，避免误清他机
            String legacy = stringRedisTemplate.opsForValue().get(PRESENCE_LEGACY_PREFIX + userId);
            if (instanceId.equals(legacy)) {
                stringRedisTemplate.delete(PRESENCE_LEGACY_PREFIX + userId);
            }
        } catch (Exception e) {
            log.debug("[IM-Cluster] presence 删除失败: userId={}, err={}", userId, e.getMessage());
        }
    }

    public void refreshPresence(String userId) {
        markOnline(userId);
    }

    /**
     * 他机 instanceId 集合（不含本机）。空 = 无他机在线。
     */
    public Set<String> remoteInstancesOf(String userId) {
        if (userId == null || userId.isBlank()) return Collections.emptySet();
        try {
            Set<String> remotes = new HashSet<>();
            Set<String> members = stringRedisTemplate.opsForSet().members(PRESENCE_SET_PREFIX + userId);
            if (members != null) {
                for (String m : members) {
                    if (m != null && !m.isBlank() && !instanceId.equals(m)) {
                        remotes.add(m);
                    }
                }
            }
            if (remotes.isEmpty()) {
                String legacy = stringRedisTemplate.opsForValue().get(PRESENCE_LEGACY_PREFIX + userId);
                if (legacy != null && !legacy.isBlank() && !instanceId.equals(legacy)) {
                    remotes.add(legacy);
                }
            }
            return remotes;
        } catch (Exception e) {
            return Collections.emptySet();
        }
    }

    /**
     * @deprecated 使用 {@link #remoteInstancesOf(String)}；保留单值语义以兼容旧调用
     * @return 任一他机 instanceId；无则 null
     */
    @Deprecated
    public String remoteInstanceOf(String userId) {
        Set<String> remotes = remoteInstancesOf(userId);
        return remotes.isEmpty() ? null : remotes.iterator().next();
    }

    /**
     * 本机未命中时：若用户在他机，发布集群消息（尽力实时）。
     * 一次广播；各非 origin 实例本机投递（无会话则空操作），覆盖多实例多端。
     *
     * @return true=已发布到他机通道（<b>不代表</b>对端已投递成功；调用方仍应写离线兜底）
     */
    public boolean publishToRemoteIfPresent(String userId, Map<String, Object> message) {
        Set<String> remotes = remoteInstancesOf(userId);
        if (remotes.isEmpty()) {
            return false;
        }
        try {
            Map<String, Object> envelope = Map.of(
                    "origin", instanceId,
                    "userId", userId,
                    "targets", remotes.stream().sorted().collect(Collectors.joining(",")),
                    "payload", message
            );
            stringRedisTemplate.convertAndSend(CLUSTER_CHANNEL, objectMapper.writeValueAsString(envelope));
            published.incrementAndGet();
            log.debug("[IM-Cluster] 转发他机: userId={}, remotes={}, origin={}", userId, remotes, instanceId);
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
            // 可选 targets：有则仅目标实例投递；无则所有非 origin 尝试本机投递（兼容旧信封）
            Object targetsObj = envelope.get("targets");
            if (targetsObj != null && !String.valueOf(targetsObj).isBlank()) {
                String targets = String.valueOf(targetsObj);
                boolean forMe = false;
                for (String t : targets.split(",")) {
                    if (instanceId.equals(t.trim())) {
                        forMe = true;
                        break;
                    }
                }
                if (!forMe) {
                    return;
                }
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
                "channel", CLUSTER_CHANNEL,
                "presenceMode", "set"
        );
    }
}
