package org.flowengine.workflow.common.cluster;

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
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * 步骤配置变更的跨实例推送桥 —— 审计报告 §9.3 C3。
 *
 * <h3>解决的问题</h3>
 * <p>{@link StepSettingChangeStreamController} 的 SSE 订阅表是<strong>进程内</strong>的
 * {@code ConcurrentHashMap}。多实例部署时，A 实例上的保存只会推给"A 实例上的订阅者"，
 * 订阅在 B 实例上的用户永远收不到变更 —— 只能靠 30 秒轮询兜底，SSE 的价值被抹平。
 *
 * <h3>方案</h3>
 * <p>沿用本仓库已有的 IM 多实例范式（{@code ImClusterPushBridge}）：Redis Pub/Sub 广播，
 * 每个实例收到消息后只投递"本机订阅者"，并用 {@code origin} 自跳过防止本机重复投递。
 * <pre>
 *   save() → @EventListener → 本机投递 + publish(origin=this)
 *                                    ↓ Redis channel
 *                       其他实例 onMessage → origin != this → 本机投递
 * </pre>
 *
 * <h3>可用性</h3>
 * <p>Redis 不可用时：{@link #start()} 捕获异常并降级为"单实例模式"（本机投递照常工作），
 * {@link #publish(String, Integer)} 捕获异常只记日志 —— <strong>绝不影响保存主链路</strong>。
 *
 * @author chenweihua
 * @since 2026-10-05
 */
@Slf4j
@Component
public class StepSettingClusterBridge implements MessageListener {

    /** 步骤配置变更广播频道 */
    public static final String CHANNEL = "workflow:step-setting:change";

    private final StringRedisTemplate stringRedisTemplate;
    private final RedisConnectionFactory connectionFactory;
    /** 仅用于组装/解析本桥的信封（纯 String/Integer），不涉及业务对象的 JavaTime 序列化 */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 本实例标识：用于 origin 自跳过，避免 Redis 回环导致本机重复投递 */
    private final String instanceId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);

    private RedisMessageListenerContainer listenerContainer;
    /** 本机投递回调（由 StepSettingChangeStreamController 注册，避免与之形成构造依赖环） */
    private volatile BiConsumer<String, Integer> localDeliverer;

    public StepSettingClusterBridge(StringRedisTemplate stringRedisTemplate,
                                    @Qualifier("lettuceConnectionFactory") RedisConnectionFactory connectionFactory) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.connectionFactory = connectionFactory;
    }

    /** 由控制器注入：只做"本机 SseEmitter 投递 + 本机缓存失效"，禁止再发集群（防环） */
    public void setLocalDeliverer(BiConsumer<String, Integer> localDeliverer) {
        this.localDeliverer = localDeliverer;
    }

    public String getInstanceId() {
        return instanceId;
    }

    @PostConstruct
    public void start() {
        try {
            listenerContainer = new RedisMessageListenerContainer();
            listenerContainer.setConnectionFactory(connectionFactory);
            listenerContainer.addMessageListener(this, new ChannelTopic(CHANNEL));
            listenerContainer.afterPropertiesSet();
            listenerContainer.start();
            log.info("[StepSetting-Cluster] 推送桥已启动 instanceId={} channel={}", instanceId, CHANNEL);
        } catch (Exception e) {
            // 降级：单实例仍可正常工作（本机投递不依赖 Redis）
            log.error("[StepSetting-Cluster] 推送桥启动失败，降级为单实例模式: {}", e.getMessage());
        }
    }

    @PreDestroy
    public void stop() {
        if (listenerContainer != null) {
            try {
                listenerContainer.stop();
            } catch (Exception ignored) {
                // 关闭失败无需处理
            }
        }
    }

    /**
     * 广播一次变更到所有实例（含本机，本机由 origin 自跳过）。
     *
     * <p>注意：<strong>即使本机当前没有订阅者也要调用</strong> —— 订阅者可能在别的实例上。
     * 失败只记日志，不影响保存主链路。
     */
    public void publish(String modelId, Integer procVersion) {
        if (modelId == null || modelId.isBlank()) {
            return;
        }
        try {
            Map<String, Object> envelope = new HashMap<>(4);
            envelope.put("origin", instanceId);
            envelope.put("modelId", modelId);
            envelope.put("procVersion", procVersion);
            stringRedisTemplate.convertAndSend(CHANNEL, objectMapper.writeValueAsString(envelope));
        } catch (Exception e) {
            log.warn("[StepSetting-Cluster] 广播失败（仅影响跨实例实时性，本机不受影响）: modelId={}, err={}",
                    modelId, e.getMessage());
        }
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String body = new String(message.getBody(), StandardCharsets.UTF_8);
            Map<String, Object> envelope = objectMapper.readValue(body, new TypeReference<>() {
            });
            String origin = String.valueOf(envelope.getOrDefault("origin", ""));
            if (instanceId.equals(origin)) {
                // 自己发的消息：本机已直接投递过，跳过，避免重复
                return;
            }
            String modelId = String.valueOf(envelope.getOrDefault("modelId", ""));
            if (modelId.isBlank()) {
                return;
            }
            Object pv = envelope.get("procVersion");
            Integer procVersion = pv instanceof Number n ? n.intValue() : null;
            BiConsumer<String, Integer> deliverer = this.localDeliverer;
            if (deliverer != null) {
                deliverer.accept(modelId, procVersion);
            }
        } catch (Exception e) {
            log.warn("[StepSetting-Cluster] 处理集群消息失败: {}", e.getMessage());
        }
    }
}
