package org.flowengine.infrastructure.im.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 20260902-新增：IM 实时推送统一门面。
 * <p>
 * 背景：之前推送逻辑散落各处且能力不齐——
 * <ul>
 *   <li>{@code ImWebSocketHandler} 有三通道推送，但它是 web 层私有方法，业务层用不了；</li>
 *   <li>{@code ImPushServiceImpl} 业务层能调，但只推 SSE + Redis Stream，前端跑在 WebSocket
 *       策略上时根本收不到 HTTP 发送路径产生的消息；</li>
 *   <li>{@code ImTransportService.pushMessageToGroup} 是空实现，群消息在轮询通道丢失。</li>
 * </ul>
 * 本门面把「一次投递、三通道兜底」收敛到一处：WebSocket（在线直推）→ SSE（在线直推）
 * → Polling 队列（离线也能拉到），业务层只管调，不用关心用户当前走哪条链路。
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
public class ImRealtimePushService {

    private final ImWebSocketSessionRegistry wsRegistry;
    private final ImSseService sseService;
    private final ImTransportService transportService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 20260908-新增：动态配置服务 */
    private final ImDynamicConfigService dynamicConfigService;

    /** 20260908-优化：背压机制，动态限流器 */
    private volatile Semaphore sendRateLimiter;

    /**
     * 初始化动态限流器
     */
    public ImRealtimePushService(ImWebSocketSessionRegistry wsRegistry, ImSseService sseService,
                                ImTransportService transportService, ImDynamicConfigService dynamicConfigService) {
        this.wsRegistry = wsRegistry;
        this.sseService = sseService;
        this.transportService = transportService;
        this.dynamicConfigService = dynamicConfigService;
        this.objectMapper = new ObjectMapper();

        // 初始化限流器
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        this.sendRateLimiter = new Semaphore(config.getSendRateLimiterPermits());

        log.info("[Push] 动态限流器初始化完成，每秒限制: {} 条", config.getSendRateLimiterPermits());
    }

    /**
     * 推送给单个用户（三通道兜底）。
     * 20260908-优化：添加背压机制，限制发送速率
     *
     * @return true=用户至少有一条实时通道在线并投递成功；false=全部离线，仅落入轮询队列
     */
    public boolean pushToUser(String userId, Map<String, Object> message) {
        if (userId == null || userId.isBlank() || message == null) return false;

        // 20260908-优化：背压机制，限流保护（使用动态配置）
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        try {
            if (!sendRateLimiter.tryAcquire(config.getRateLimitTimeoutMs(), TimeUnit.MILLISECONDS)) {
                log.warn("[Push] 发送速率过快，触发限流: userId={}, type={}", userId, message.get("type"));
                return false;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[Push] 限流等待被中断: userId={}", userId);
            return false;
        }

        String json;
        try {
            json = objectMapper.writeValueAsString(message);
        } catch (Exception e) {
            log.error("[Push] JSON 序列化失败，消息丢弃: userId={}, err={}", userId, e.getMessage());
            return false;
        }

        boolean delivered = false;

        // 1. WebSocket：用户当前连着 WS 就直推，延迟最低
        if (wsRegistry.send(userId, json)) {
            delivered = true;
        }

        // 2. SSE：用户也可能只连了 SSE（降级策略），同样直推
        if (sseService.isUserOnline(userId)) {
            sseService.pushMessage(userId, message);
            delivered = true;
        }

        // 3. Polling 队列兜底：用户走轮询策略或刚断线时，消息排队等他来拉。
        //    注意这里无条件入队——轮询队列本身有容量与过期清理，重复投递由客户端按 cid 去重。
        try {
            transportService.pushMessage(userId, message);
        } catch (Exception e) {
            log.warn("[Push] 轮询队列写入失败: userId={}, err={}", userId, e.getMessage());
        }

        if (!delivered) {
            log.debug("[Push] 用户无实时通道，仅入轮询队列: userId={}, type={}", userId, message.get("type"));
        }
        return delivered;
    }

    /**
     * 群消息推送：按传入的成员列表逐个投递。
     * <p>
     * 成员列表由调用方（业务层）查好传进来，本门面不依赖具体的群仓储实现，保持基础设施层无业务耦合。
     *
     * @param memberIds 群成员 userId（可含发送者本人，由 excludeSelf 决定是否跳过）
     * @return 实际实时送达的人数
     */
    public int pushToGroup(List<String> memberIds, Map<String, Object> message, String excludeUserId) {
        if (memberIds == null || memberIds.isEmpty() || message == null) return 0;

        int delivered = 0;
        for (String memberId : memberIds) {
            if (memberId == null || memberId.isBlank()) continue;
            if (memberId.equals(excludeUserId)) continue;
            if (pushToUser(memberId, message)) {
                delivered++;
            }
        }
        return delivered;
    }

    /** 广播给全部 WebSocket 在线用户（上下线通知等），excludeUserIds 可为空。 */
    public void broadcastToWebSocket(String json, Set<String> excludeUserIds) {
        wsRegistry.broadcast(json, excludeUserIds);
    }

    /** 判断用户在任意实时通道上是否在线（WS 或 SSE）。 */
    public boolean isOnline(String userId) {
        if (userId == null || userId.isBlank()) return false;
        return wsRegistry.isOnline(userId) || sseService.isUserOnline(userId);
    }

    /** 批量推送同一条消息给多个用户，返回实时送达人数。 */
    public int pushToUsers(Collection<String> userIds, Map<String, Object> message) {
        if (userIds == null || userIds.isEmpty()) return 0;
        int delivered = 0;
        for (String userId : userIds) {
            if (pushToUser(userId, message)) delivered++;
        }
        return delivered;
    }

    /**
     * 20260908-新增：响应动态配置变更
     */
    public synchronized void onDynamicConfigChanged() {
        ImDynamicConfigService.DynamicConfig newConfig = dynamicConfigService.getCurrentConfig();
        log.info("[Push] 响应动态配置变更: 新配置={}", newConfig);

        // 重新创建限流器
        int oldPermits = sendRateLimiter.availablePermits() + sendRateLimiter.getQueueLength();
        int newPermits = newConfig.getSendRateLimiterPermits();

        if (oldPermits != newPermits) {
            sendRateLimiter = new Semaphore(newPermits);
            log.info("[Push] 限流器已更新: {} -> {} permits/second", oldPermits, newPermits);
        }
    }

    /**
     * 获取统计信息
     */
    public Map<String, Object> getStats() {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        return Map.of(
                "rateLimiterPermits", config.getSendRateLimiterPermits(),
                "rateLimitTimeoutMs", config.getRateLimitTimeoutMs(),
                "currentScale", dynamicConfigService.getCurrentScale().name(),
                "availablePermits", sendRateLimiter.availablePermits(),
                "queueLength", sendRateLimiter.getQueueLength()
        );
    }
}
