package org.flowengine.infrastructure.im.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.common.ImPushTypeConstants;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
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
    private final ImPushBackPressureService backPressureService;

    private volatile Semaphore sendRateLimiter;

    public ImRealtimePushService(ImWebSocketSessionRegistry wsRegistry,
                                 ImSseService sseService,
                                 ImTransportService transportService,
                                 ImDynamicConfigService dynamicConfigService,
                                 ImClusterPushBridge clusterPushBridge,
                                 ImWebTransportSessionRegistry wtRegistry,
                                 @Qualifier("imBroadcastExecutor") ExecutorService broadcastExecutor,
                                 ImPushBackPressureService backPressureService) {
        this.wsRegistry = wsRegistry;
        this.sseService = sseService;
        this.transportService = transportService;
        this.dynamicConfigService = dynamicConfigService;
        this.clusterPushBridge = clusterPushBridge;
        this.wtRegistry = wtRegistry;
        this.broadcastExecutor = broadcastExecutor;
        this.backPressureService = backPressureService;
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
     * <p>
     * 返回值语义（20261001 批次 B，G2-1/G2-5/G2-6 修订）：
     * <ul>
     *   <li>true = 本机实时通道已提交（调用方不必写离线）</li>
     *   <li>false = 未实时送达：背压（含 per-user 积压上限）、频率超限、
     *   限流超时/中断，或本机无实时通道（已尽力集群转发）；调用方应写离线兜底</li>
     * </ul>
     * 背压/限流失败<b>不再</b>"仍尝试投递"，直接返回 false 走统一降级路径，
     * 避免限流器形同虚设（G2-1），并保证 per-user 背压真正生效（G2-5）。
     */
    public boolean pushToUser(String userId, Map<String, Object> message) {
        if (userId == null || userId.isBlank() || message == null) return false;

        // G2-5：背压检查并入 per-user 积压上限；失败即降级，不再"仍尝试投递"
        if (!backPressureService.canPush(userId)) {
            log.warn("[Push] 背压拒绝，降级离线: userId={}, type={}", userId, message.get("type"));
            return false;
        }

        // G2-6：per-user 秒级频率桶接入主路径（此前无任何生产调用方，频率限制形同虚设）
        if (!backPressureService.checkPushRate(userId)) {
            log.debug("[Push] 用户推送频率超限，降级离线: userId={}, type={}", userId, message.get("type"));
            return false;
        }

        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        boolean acquired = false;
        try {
            acquired = sendRateLimiter.tryAcquire(config.getRateLimitTimeoutMs(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            // G2-1：限流等待被中断 → 不再"仍尝试投递"，走降级路径
            log.warn("[Push] 限流等待被中断，降级离线: userId={}, type={}", userId, message.get("type"));
            return false;
        }
        if (!acquired) {
            // G2-1：限流超时 → 不再"仍尝试投递"，走降级路径
            log.warn("[Push] 发送限流超时，降级离线: userId={}, type={}", userId, message.get("type"));
            return false;
        }

        try {
            backPressureService.incrementPending(userId, 1);

            boolean local = deliverLocalOnly(userId, message);
            if (local) {
                clusterPushBridge.refreshPresence(userId);
                return true;
            }
            // 本机无连接：尽力转发他机；Pub/Sub 成功 ≠ 已送达 → 返回 false 写离线
            boolean remotePublished = clusterPushBridge.publishToRemoteIfPresent(userId, message);
            if (remotePublished) {
                log.debug("[Push] 已集群转发但仍需离线兜底: userId={}, type={}", userId, message.get("type"));
            }
            return false;
        } finally {
            // G2-2 修复：onPushComplete 移到 finally，任何异常路径（deliverLocalOnly 抛错等）
            // 都能归还 pending 计数，避免 currPending/peakPending 只涨不跌、误触全局背压。
            backPressureService.onPushComplete(userId, 1);
            sendRateLimiter.release();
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
        try {
            if (wsRegistry.send(userId, json)) {
                delivered = true;
            }
        } catch (RuntimeException e) {
            // P2-16: WebSocket队列满时记录警告，继续尝试其他通道
            if (e.getMessage() != null && e.getMessage().contains("触发离线兜底")) {
                log.warn("[Push] WebSocket发送队列已满，继续尝试其他通道: userId={}", userId);
            } else {
                throw e;
            }
        }

        // 2. SSE
        if (sseService.isUserOnline(userId)) {
            sseService.pushMessage(userId, message);
            delivered = true;
        }

        // 3. Polling 兜底：仅当 WT/WS/SSE 均未送达时入队，避免已实时送达再重复排队
        if (!delivered) {
            try {
                transportService.pushMessage(userId, message);
            } catch (Exception e) {
                log.warn("[Push] 轮询队列写入失败: userId={}, err={}", userId, e.getMessage());
            }
            log.debug("[Push] 本机无实时通道，已入 Polling: userId={}, type={}", userId, message.get("type"));
        }
        return delivered;
    }

    /**
     * 群消息推送结果：在线送达数 + 需写离线队列的成员。
     */
    public record GroupPushResult(int delivered, List<String> offlineUserIds) {
        public int offlineCount() {
            return offlineUserIds == null ? 0 : offlineUserIds.size();
        }
    }

    /**
     * 群消息推送：成员列表有界并行投递（复用 imBroadcastExecutor）。
     *
     * @return 本机/集群实时送达人数（不含离线成员）
     */
    public int pushToGroup(List<String> memberIds, Map<String, Object> message, String excludeUserId) {
        return pushToGroupDetailed(memberIds, message, excludeUserId).delivered();
    }

    /**
     * 群消息推送（详细结果）：并行投递并返回未实时送达的成员，供写离线队列。
     * <p>
     * 小群（≤8）串行省调度；大群走虚拟线程广播池并行。
     */
    public GroupPushResult pushToGroupDetailed(List<String> memberIds, Map<String, Object> message, String excludeUserId) {
        if (memberIds == null || memberIds.isEmpty() || message == null) {
            return new GroupPushResult(0, List.of());
        }

        List<String> targets = new ArrayList<>(memberIds.size());
        for (String memberId : memberIds) {
            if (memberId == null || memberId.isBlank()) continue;
            if (memberId.equals(excludeUserId)) continue;
            targets.add(memberId);
        }
        if (targets.isEmpty()) {
            return new GroupPushResult(0, List.of());
        }

        if (targets.size() <= 8) {
            int delivered = 0;
            List<String> offline = new ArrayList<>();
            for (String id : targets) {
                if (pushToUser(id, message)) {
                    delivered++;
                } else {
                    offline.add(id);
                }
            }
            return new GroupPushResult(delivered, List.copyOf(offline));
        }

        AtomicInteger delivered = new AtomicInteger();
        ConcurrentLinkedQueue<String> offlineQ = new ConcurrentLinkedQueue<>();
        Set<String> pending = ConcurrentHashMap.newKeySet();
        pending.addAll(targets);
        List<CompletableFuture<Void>> futures = new ArrayList<>(targets.size());
        for (String id : targets) {
            futures.add(CompletableFuture.runAsync(() -> {
                try {
                    if (pushToUser(id, message)) {
                        delivered.incrementAndGet();
                    } else {
                        offlineQ.add(id);
                    }
                } catch (Exception e) {
                    // G2-3 修复：并行分支逐成员捕获异常并入 offlineQ，
                    // 避免成员异常被静默吞掉导致消息丢失（与串行分支行为对齐）。
                    log.warn("[Push] 群推成员异常，转入离线兜底: userId={}, err={}", id, e.getMessage());
                    offlineQ.add(id);
                } finally {
                    pending.remove(id);
                }
            }, broadcastExecutor));
        }
        try {
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                    .get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("[Push] 群并行推送未全部完成: size={}, pending={}, err={}",
                    targets.size(), pending.size(), e.getMessage());
            // 超时仍未结束的成员走离线兜底，避免静默丢投递
            offlineQ.addAll(pending);
            pending.clear();
        }
        return new GroupPushResult(delivered.get(), List.copyOf(offlineQ));
    }

    public void broadcastToWebSocket(String json, Set<String> excludeUserIds) {
        wsRegistry.broadcast(json, excludeUserIds);
    }

    public boolean isOnline(String userId) {
        if (userId == null || userId.isBlank()) return false;
        if (wtRegistry.isOnline(userId) || wsRegistry.isOnline(userId) || sseService.isUserOnline(userId)) {
            return true;
        }
        return !clusterPushBridge.remoteInstancesOf(userId).isEmpty();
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

    /**
     * 推送正在输入状态事件
     *
     * @param toUserId      接收推送的用户ID
     * @param fromUserId    正在输入的用户ID
     * @param sessionType   会话类型（friend/group）
     * @param isTyping      是否正在输入
     * @param sessionId     会话目标：私聊为对方用户ID，群聊为群ID（供前端匹配会话）
     */
    public void pushTypingEvent(String toUserId, String fromUserId, String sessionType, boolean isTyping, String sessionId) {
        Map<String, Object> typingMessage = Map.of(
                "type", ImPushTypeConstants.TYPING,
                "fromUserId", fromUserId,
                "toUserId", toUserId,
                "sessionId", sessionId != null ? sessionId : toUserId,
                "sessionType", sessionType,
                "isTyping", isTyping,
                "timestamp", System.currentTimeMillis()
        );
        pushToUser(toUserId, typingMessage);
        log.debug("[Push] 推送typing事件: to={}, from={}, sessionId={}, type={}, isTyping={}",
                toUserId, fromUserId, sessionId, sessionType, isTyping);
    }

    /** 兼容旧调用：sessionId 默认等于 toUserId（私聊场景） */
    public void pushTypingEvent(String toUserId, String fromUserId, String sessionType, boolean isTyping) {
        pushTypingEvent(toUserId, fromUserId, sessionType, isTyping, toUserId);
    }
}
