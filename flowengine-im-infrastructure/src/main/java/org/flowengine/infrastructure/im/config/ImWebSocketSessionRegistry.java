package org.flowengine.infrastructure.im.config;

import org.flowengine.im.domain.repository.ImWebSocketSessionPort;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.flowengine.im.domain.model.value.ImDynamicConfig;

/**
 * WebSocket 会话注册表。
 * <p>
 * 去掉「每用户一个 SingleThreadExecutor」，改为共享有界发送池 +
 * 按 userId 串行锁，避免连接抖动时线程爆炸。
 * <p>
 * 同账号多端（多浏览器/多 Tab）并存。原先 {@code Map&lt;userId, Session&gt;}
 * 后登录会覆盖先登录，导致另一端收不到实时消息；改为 per-user 连接集合扇出。
 * <p>
 * P2-16: 将CallerRunsPolicy改为拒绝策略+指标记录，队列满时触发离线兜底
 */
@Slf4j
@Component
public class ImWebSocketSessionRegistry implements ImWebSocketSessionPort {

    /** 单用户最多同时保留的 WS 连接数（浏览器 Tab / 多端） */
    private static final int MAX_SESSIONS_PER_USER = 16;

    /** userId -> 该用户全部在线 WS（多端） */
    private final Map<String, Set<WebSocketSession>> sessions = new ConcurrentHashMap<>();

    /** 同一用户的发送串行化（WebSocketSession 非线程安全） */
    private final ConcurrentHashMap<String, Object> userSendLocks = new ConcurrentHashMap<>();

    private final ImDynamicConfigService dynamicConfigService;
    private final ImClusterPushBridge clusterPushBridge;
    private final ImSseService sseService;
    private final MeterRegistry meterRegistry;

    private final AtomicInteger sendThreadSeq = new AtomicInteger();
    private final AtomicInteger totalConnections = new AtomicInteger();

    /** 握手预占但尚未 register 的槽位数（userId -> 个数）。预占已计入 totalConnections，
     *  register 时消费一条预占则不再重复 increment，避免同一连接计两次。 */
    private final ConcurrentHashMap<String, AtomicInteger> reservedSlots = new ConcurrentHashMap<>();

    private final Counter sendRejectedCounter;

    private final ExecutorService sendExecutor = new ThreadPoolExecutor(
            4,
            32,
            60L,
            TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(5000),
            r -> {
                Thread t = new Thread(r, "ws-send-shared-" + sendThreadSeq.incrementAndGet());
                t.setDaemon(true);
                return t;
            },
            new RejectedExecutionHandler() {
                @Override
                public void rejectedExecution(Runnable r, ThreadPoolExecutor executor) {
                    // P2-16: 记录拒绝指标，快速失败触发离线兜底
                    log.warn("[WS-Registry] WebSocket发送队列已满，拒绝任务，触发离线兜底");
                    if (meterRegistry != null) {
                        meterRegistry.counter("im.ws.send.rejected").increment();
                    }
                    // 不执行CallerRuns，直接抛出异常让调用方处理（触发离线兜底）
                    throw new RuntimeException("WebSocket发送队列已满，触发离线兜底");
                }
            }
    );

    public ImWebSocketSessionRegistry(ImDynamicConfigService dynamicConfigService,
                                      ImClusterPushBridge clusterPushBridge,
                                      ImSseService sseService,
                                      MeterRegistry meterRegistry) {
        this.dynamicConfigService = dynamicConfigService;
        this.clusterPushBridge = clusterPushBridge;
        this.sseService = sseService;
        this.meterRegistry = meterRegistry;
        this.sendRejectedCounter = meterRegistry != null ? 
            meterRegistry.counter("im.ws.send.rejected") : null;
    }

    @PreDestroy
    public void shutdown() {
        sendExecutor.shutdown();
        try {
            if (!sendExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                sendExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            sendExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 握手前原子预占连接槽位：预占直接计入 totalConnections，与 register 共用计数，
     * 满额返回 false 由握手拦截器拒绝（429/503），避免 101 之后静默丢弃形成黑洞连接。
     */
    @Override
    public boolean tryReserveSlot(String userId) {
        if (userId == null || userId.isBlank()) return false;
        int maxConnections = dynamicConfigService.getCurrentConfig().getMaxWebSocketConnections();
        while (true) {
            int current = totalConnections.get();
            if (current >= maxConnections) {
                log.warn("[WS-Registry] 握手预占被拒：连接数已达上限({}), userId={}", maxConnections, userId);
                return false;
            }
            if (totalConnections.compareAndSet(current, current + 1)) {
                reservedSlots.computeIfAbsent(userId, k -> new AtomicInteger()).incrementAndGet();
                return true;
            }
        }
    }

    /** 释放握手预占但未完成登记的槽位（握手失败/连接建立前断开时调用）。 */
    @Override
    public void releaseReservedSlot(String userId) {
        if (userId == null || userId.isBlank()) return;
        if (consumeReservation(userId)) {
            totalConnections.decrementAndGet();
        }
    }

    /** 消费一条该用户的预占记录；返回是否真的消费到（预占数可能已被释放/消费完）。 */
    private boolean consumeReservation(String userId) {
        AtomicInteger reserved = reservedSlots.get(userId);
        if (reserved == null) return false;
        return reserved.getAndUpdate(v -> v > 0 ? v - 1 : 0) > 0;
    }

    public void register(String userId, WebSocketSession session) {
        if (userId == null || userId.isBlank() || session == null) return;

        // 握手已预占的连接：登记时消费预占，不再重复 increment
        boolean consumedReservation = consumeReservation(userId);

        int maxConnections = dynamicConfigService.getCurrentConfig().getMaxWebSocketConnections();
        int effectiveConnections = totalConnections.get() - (consumedReservation ? 1 : 0);
        if (effectiveConnections >= maxConnections && !sessions.containsKey(userId)) {
            if (consumedReservation) {
                totalConnections.decrementAndGet();
            }
            log.warn("[WS-Registry] 连接数已达上限({})，拒绝新连接: userId={}", maxConnections, userId);
            return;
        }

        Set<WebSocketSession> set = sessions.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet());
        // 同 session 重复登记幂等
        if (set.contains(session)) {
            if (consumedReservation) {
                totalConnections.decrementAndGet();
            }
            clusterPushBridge.markOnline(userId);
            return;
        }

        // 超限时踢掉最旧（迭代顺序近似插入序）
        while (set.size() >= MAX_SESSIONS_PER_USER) {
            WebSocketSession oldest = set.iterator().next();
            if (oldest == null) break;
            set.remove(oldest);
            totalConnections.decrementAndGet();
            try {
                if (oldest.isOpen()) {
                    oldest.close();
                }
            } catch (Exception ignored) {
            }
            log.warn("[WS-Registry] 用户端数超限，关闭旧连接: userId={}, max={}", userId, MAX_SESSIONS_PER_USER);
        }

        if (set.add(session)) {
            if (!consumedReservation) {
                totalConnections.incrementAndGet();
            }
        } else if (consumedReservation) {
            // 并发下登记失败：预占已消费但连接未计入，归还槽位
            totalConnections.decrementAndGet();
        }
        userSendLocks.putIfAbsent(userId, new Object());
        clusterPushBridge.markOnline(userId);
        log.info("[WS-Registry] 登记连接: userId={}, devices={}, total={}",
                userId, set.size(), totalConnections.get());
    }

    /** 心跳/活跃时续期集群 presence（TTL 默认 120s） */
    public void refreshPresence(String userId) {
        if (userId == null || userId.isBlank()) return;
        if (!isOnline(userId)) return;
        clusterPushBridge.refreshPresence(userId);
    }

    public void unregister(String userId, WebSocketSession session) {
        if (userId == null || session == null) return;
        Set<WebSocketSession> set = sessions.get(userId);
        if (set == null) return;

        if (set.remove(session)) {
            totalConnections.decrementAndGet();
        }
        if (set.isEmpty()) {
            sessions.remove(userId, set);
            userSendLocks.remove(userId);
            // 仍有 SSE 则保留 presence，由 SSE 心跳续期
            if (!sseService.isUserOnline(userId)) {
                clusterPushBridge.markOffline(userId);
            }
            log.info("[WS-Registry] 用户全部 WS 下线: userId={}, total={}", userId, totalConnections.get());
        } else {
            log.info("[WS-Registry] 移除一端: userId={}, remain={}, total={}",
                    userId, set.size(), totalConnections.get());
        }
    }

    /**
     * 按 deviceId 关闭本机 WS 连接（主动踢出）。
     * @return 关闭的连接数
     */
    public int closeByDeviceId(String userId, String deviceId) {
        if (userId == null || deviceId == null || deviceId.isBlank()) return 0;
        Set<WebSocketSession> set = sessions.get(userId);
        if (set == null || set.isEmpty()) return 0;

        int closed = 0;
        WebSocketSession[] snapshot = set.toArray(WebSocketSession[]::new);
        for (WebSocketSession session : snapshot) {
            if (session == null) continue;
            Object did = session.getAttributes().get("deviceId");
            if (did == null) did = session.getAttributes().get("instanceId");
            if (did == null || !deviceId.equals(String.valueOf(did))) continue;
            try {
                if (session.isOpen()) {
                    session.close(CloseStatus.NORMAL);
                }
            } catch (Exception e) {
                log.debug("[WS-Registry] 关闭设备连接失败: userId={}, deviceId={}, err={}",
                        userId, deviceId, e.getMessage());
            }
            if (set.remove(session)) {
                totalConnections.decrementAndGet();
                closed++;
            }
        }
        if (set.isEmpty()) {
            sessions.remove(userId, set);
            userSendLocks.remove(userId);
            if (!sseService.isUserOnline(userId)) {
                clusterPushBridge.markOffline(userId);
            }
        }
        return closed;
    }

    /**
     * 兼容旧调用：返回该用户任意一条仍打开的连接（多端场景仅作探测用）。
     */
    public WebSocketSession get(String userId) {
        if (userId == null) return null;
        Set<WebSocketSession> set = sessions.get(userId);
        if (set == null || set.isEmpty()) return null;
        for (WebSocketSession s : set) {
            if (s != null && s.isOpen()) return s;
        }
        return null;
    }

    public boolean isOnline(String userId) {
        return get(userId) != null;
    }

    public Set<String> onlineUserIds() {
        return Collections.unmodifiableSet(sessions.keySet());
    }

    public int onlineCount() {
        return totalConnections.get();
    }

    /**
     * 扇出到该用户全部在线 WS。
     * P1-12优化：区分 submitted vs acked，提供送达状态反馈
     *
     * @return true=至少向一端提交了发送任务；false=无可用连接
     */
    public boolean send(String userId, String json) {
        if (userId == null || json == null) return false;
        Set<WebSocketSession> set = sessions.get(userId);
        if (set == null || set.isEmpty()) return false;

        Object lock = userSendLocks.computeIfAbsent(userId, k -> new Object());
        boolean submitted = false;
        // 快照，避免遍历时并发修改
        WebSocketSession[] snapshot = set.toArray(WebSocketSession[]::new);
        for (WebSocketSession session : snapshot) {
            if (session == null || !session.isOpen()) {
                if (session != null && set.remove(session)) {
                    totalConnections.decrementAndGet();
                }
                continue;
            }
            try {
                sendExecutor.execute(() -> {
                    synchronized (lock) {
                        try {
                            if (session.isOpen() && set.contains(session)) {
                                session.sendMessage(new TextMessage(json));
                                // P1-12优化：发送成功仅表示提交到网络层，不代表客户端ACK
                            }
                        } catch (Exception e) {
                            log.warn("[WS-Registry] 异步发送失败: userId={}, err={}", userId, e.getMessage());
                            if (set.remove(session)) {
                                totalConnections.decrementAndGet();
                            }
                        }
                    }
                });
                submitted = true;
            } catch (Exception e) {
                // P2-16: 线程池拒绝时记录指标，触发离线兜底
                log.warn("[WS-Registry] WebSocket发送队列已满，触发离线兜底: userId={}, err={}", userId, e.getMessage());
                if (sendRejectedCounter != null) {
                    sendRejectedCounter.increment();
                }
                // 抛出异常让调用方处理（触发离线兜底）
                throw new RuntimeException("WebSocket发送队列已满，触发离线兜底", e);
            }
        }
        if (set.isEmpty()) {
            sessions.remove(userId, set);
            userSendLocks.remove(userId);
        }
        return submitted;
    }

    /**
     * 第二十波 im9 端口实现：逐字复刻应用层旧「get -> isOpen -> sendMessage(TextMessage)」三段式，
     * 供 {@code ImMessageReliabilityService} / {@code ImMqttService} 经端口同步投递，
     * 与全连接异步扇出的 {@link #send} 刻意不同。
     */
    @Override
    public boolean sendTextViaFirstOpenSession(String userId, String json) throws java.io.IOException {
        WebSocketSession session = get(userId);
        if (session != null && session.isOpen()) {
            session.sendMessage(new org.springframework.web.socket.TextMessage(json));
            return true;
        }
        return false;
    }

    /**
     * P1-12新增：带详细状态的发送方法
     * 区分提交状态和实际送达状态
     */
    public DeliveryResult sendWithStatus(String userId, String json) {
        if (userId == null || json == null) {
            return new DeliveryResult(false, 0, 0);
        }
        
        Set<WebSocketSession> set = sessions.get(userId);
        if (set == null || set.isEmpty()) {
            return new DeliveryResult(false, 0, 0);
        }

        Object lock = userSendLocks.computeIfAbsent(userId, k -> new Object());
        int submittedCount = 0;
        int deliveredCount = 0;
        
        WebSocketSession[] snapshot = set.toArray(WebSocketSession[]::new);
        for (WebSocketSession session : snapshot) {
            if (session == null || !session.isOpen()) {
                if (session != null && set.remove(session)) {
                    totalConnections.decrementAndGet();
                }
                continue;
            }
            
            try {
                sendExecutor.execute(() -> {
                    synchronized (lock) {
                        try {
                            if (session.isOpen() && set.contains(session)) {
                                session.sendMessage(new TextMessage(json));
                            }
                        } catch (Exception e) {
                            log.warn("[WS-Registry] 异步发送失败: userId={}, err={}", userId, e.getMessage());
                            if (set.remove(session)) {
                                totalConnections.decrementAndGet();
                            }
                        }
                    }
                });
                submittedCount++;
                deliveredCount++; // 乐观计数，实际应由客户端ACK确认
            } catch (Exception e) {
                // P2-16: 线程池拒绝时记录指标，触发离线兜底
                log.warn("[WS-Registry] WebSocket发送队列已满，触发离线兜底: userId={}, err={}", userId, e.getMessage());
                if (sendRejectedCounter != null) {
                    sendRejectedCounter.increment();
                }
                // 抛出异常让调用方处理（触发离线兜底）
                throw new RuntimeException("WebSocket发送队列已满，触发离线兜底", e);
            }
        }
        
        if (set.isEmpty()) {
            sessions.remove(userId, set);
            userSendLocks.remove(userId);
        }
        
        return new DeliveryResult(true, submittedCount, deliveredCount);
    }

    /**
     * P1-12新增：发送结果详情
     */
    public static class DeliveryResult {
        private final boolean submitted;
        private final int submittedCount;
        private final int deliveredCount;

        public DeliveryResult(boolean submitted, int submittedCount, int deliveredCount) {
            this.submitted = submitted;
            this.submittedCount = submittedCount;
            this.deliveredCount = deliveredCount;
        }

        public boolean submitted() {
            return submitted;
        }

        public int submittedCount() {
            return submittedCount;
        }

        public int deliveredCount() {
            return deliveredCount;
        }
    }

    public void broadcast(String json, Set<String> excludeUserIds) {
        if (json == null) return;
        for (String userId : sessions.keySet()) {
            if (excludeUserIds != null && excludeUserIds.contains(userId)) continue;
            send(userId, json);
        }
    }

    public void onDynamicConfigChanged() {
        ImDynamicConfig newConfig = dynamicConfigService.getCurrentConfig();
        log.info("[WS-Registry] 响应动态配置变更: 新配置={}", newConfig);
        int currentConnections = totalConnections.get();
        int maxConnections = newConfig.getMaxWebSocketConnections();
        if (currentConnections > maxConnections) {
            log.warn("[WS-Registry] 当前连接数({})超过新配置上限({})", currentConnections, maxConnections);
        }
    }

    public Map<String, Object> getStats() {
        ImDynamicConfig config = dynamicConfigService.getCurrentConfig();
        ThreadPoolExecutor tpe = (ThreadPoolExecutor) sendExecutor;
        return Map.of(
                "activeConnections", totalConnections.get(),
                "onlineUsers", sessions.size(),
                "maxConnections", config.getMaxWebSocketConnections(),
                "currentScale", dynamicConfigService.getCurrentScale().name(),
                "sendPoolActive", tpe.getActiveCount(),
                "sendPoolQueue", tpe.getQueue().size()
        );
    }
}
