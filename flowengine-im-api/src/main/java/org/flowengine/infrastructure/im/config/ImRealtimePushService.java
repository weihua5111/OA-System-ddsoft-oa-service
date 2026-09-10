package org.flowengine.infrastructure.im.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 20260902-新增：IM 实时推送统一门面。
 * <p>
 * 20260911：接入多实例集群桥；群推送走有界并行；限流许可 finally release。
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
public class ImRealtimePushService {

    private final ImWebSocketSessionRegistry wsRegistry;
    private final ImSseService sseService;
    private final ImTransportService transportService;
    private final ImClusterPushBridge clusterPushBridge;
    private final ImWebTransportSessionRegistry wtRegistry;
    private final ObjectMapper objectMapper;
    private final ImDynamicConfigService dynamicConfigService;
    private final ExecutorService broadcastExecutor;

    private volatile Semaphore sendRateLimiter;

    public ImRealtimePushService(ImWebSocketSessionRegistry wsRegistry,
                                 ImSseService sseService,
                                 ImTransportService transportService,
                                 ImDynamicConfigService dynamicConfigService,
                                 ImClusterPushBridge clusterPushBridge,
                                 ImWebTransportSessionRegistry wtRegistry,
                                 @Qualifier("imBroadcastExecutor") ExecutorService broadcastExecutor) {
        this.wsRegistry = wsRegistry;
        this.sseService = sseService;
        this.transportService = transportService;
        this.dynamicConfigService = dynamicConfigService;
        this.clusterPushBridge = clusterPushBridge;
        this.wtRegistry = wtRegistry;
        this.broadcastExecutor = broadcastExecutor;
        this.objectMapper = new ObjectMapper();

        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        this.sendRateLimiter = new Semaphore(config.getSendRateLimiterPermits());
        log.info("[Push] 动态限流器初始化完成，每秒限制: {} 条", config.getSendRateLimiterPermits());
    }

    @PostConstruct
    public void wireClusterLocalDeliver() {
        clusterPushBridge.setLocalDeliverer(this::deliverLocalOnly);
    }

    /**
     * 推送给单个用户（本机三通道 + 他机集群转发）。
     *
     * @return true=本机实时送达，或已转发他机 presence；false=全离线（调用方应写离线队列）
     */
    public boolean pushToUser(String userId, Map<String, Object> message) {
        if (userId == null || userId.isBlank() || message == null) return false;

        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        boolean acquired = false;
        try {
            acquired = sendRateLimiter.tryAcquire(config.getRateLimitTimeoutMs(), TimeUnit.MILLISECONDS);
            if (!acquired) {
                log.warn("[Push] 发送速率过快，触发限流: userId={}, type={}", userId, message.get("type"));
                return false;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[Push] 限流等待被中断: userId={}", userId);
            return false;
        }

        try {
            boolean local = deliverLocalOnly(userId, message);
            if (local) {
                clusterPushBridge.refreshPresence(userId);
                return true;
            }
            // 本机无连接：若他机有 presence，走 Pub/Sub，避免误判离线
            return clusterPushBridge.publishToRemoteIfPresent(userId, message);
        } finally {
            if (acquired) {
                sendRateLimiter.release();
            }
        }
    }

    /**
     * 仅本机投递（WebTransport → WS → SSE → Polling），不发集群。
     */
    boolean deliverLocalOnly(String userId, Map<String, Object> message) {
        if (userId == null || userId.isBlank() || message == null) return false;

        String json;
        try {
            json = objectMapper.writeValueAsString(message);
        } catch (Exception e) {
            log.error("[Push] JSON 序列化失败，消息丢弃: userId={}, err={}", userId, e.getMessage());
            return false;
        }

        boolean delivered = false;

        // 0. WebTransport：QUIC 多路复用，优先（有真实会话时）
        if (wtRegistry.send(userId, json)) {
            delivered = true;
        }

        // 1. WebSocket
        if (wsRegistry.send(userId, json)) {
            delivered = true;
        }

        // 2. SSE
        if (sseService.isUserOnline(userId)) {
            sseService.pushMessage(userId, message);
            delivered = true;
        }

        // 3. Polling 兜底
        try {
            transportService.pushMessage(userId, message);
        } catch (Exception e) {
            log.warn("[Push] 轮询队列写入失败: userId={}, err={}", userId, e.getMessage());
        }

        if (!delivered) {
            log.debug("[Push] 本机无实时通道: userId={}, type={}", userId, message.get("type"));
        }
        return delivered;
    }

    /**
     * 群消息推送：成员列表有界并行投递（复用 imBroadcastExecutor）。
     */
    public int pushToGroup(List<String> memberIds, Map<String, Object> message, String excludeUserId) {
        if (memberIds == null || memberIds.isEmpty() || message == null) return 0;

        List<String> targets = new ArrayList<>(memberIds.size());
        for (String memberId : memberIds) {
            if (memberId == null || memberId.isBlank()) continue;
            if (memberId.equals(excludeUserId)) continue;
            targets.add(memberId);
        }
        if (targets.isEmpty()) return 0;

        // 小群串行更省调度；大群并行
        if (targets.size() <= 8) {
            int delivered = 0;
            for (String id : targets) {
                if (pushToUser(id, message)) delivered++;
            }
            return delivered;
        }

        AtomicInteger delivered = new AtomicInteger();
        List<CompletableFuture<Void>> futures = new ArrayList<>(targets.size());
        for (String id : targets) {
            futures.add(CompletableFuture.runAsync(() -> {
                if (pushToUser(id, message)) {
                    delivered.incrementAndGet();
                }
            }, broadcastExecutor));
        }
        try {
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                    .get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("[Push] 群并行推送未全部完成: size={}, err={}", targets.size(), e.getMessage());
        }
        return delivered.get();
    }

    public void broadcastToWebSocket(String json, Set<String> excludeUserIds) {
        wsRegistry.broadcast(json, excludeUserIds);
    }

    public boolean isOnline(String userId) {
        if (userId == null || userId.isBlank()) return false;
        if (wtRegistry.isOnline(userId) || wsRegistry.isOnline(userId) || sseService.isUserOnline(userId)) {
            return true;
        }
        return clusterPushBridge.remoteInstanceOf(userId) != null;
    }

    public int pushToUsers(Collection<String> userIds, Map<String, Object> message) {
        if (userIds == null || userIds.isEmpty()) return 0;
        return pushToGroup(userIds instanceof List ? (List<String>) userIds : List.copyOf(userIds), message, null);
    }

    public synchronized void onDynamicConfigChanged() {
        ImDynamicConfigService.DynamicConfig newConfig = dynamicConfigService.getCurrentConfig();
        log.info("[Push] 响应动态配置变更: 新配置={}", newConfig);
        int oldPermits = sendRateLimiter.availablePermits() + sendRateLimiter.getQueueLength();
        int newPermits = newConfig.getSendRateLimiterPermits();
        if (oldPermits != newPermits) {
            sendRateLimiter = new Semaphore(newPermits);
            log.info("[Push] 限流器已更新: {} -> {} permits/second", oldPermits, newPermits);
        }
    }

    public Map<String, Object> getStats() {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        return Map.of(
                "rateLimiterPermits", config.getSendRateLimiterPermits(),
                "rateLimitTimeoutMs", config.getRateLimitTimeoutMs(),
                "currentScale", dynamicConfigService.getCurrentScale().name(),
                "availablePermits", sendRateLimiter.availablePermits(),
                "queueLength", sendRateLimiter.getQueueLength(),
                "cluster", clusterPushBridge.getStats()
        );
    }
}
