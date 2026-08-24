package org.flowengine.infrastructure.im.config;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 20260321-陈伟华-轮询传输服务
 * 20260526-陈伟华-稳定性增强：
 *   - 添加消息队列长度限制，防止内存泄漏
 *   - 添加超时请求清理机制，防止僵尸请求累积
 *   - 使用 LinkedBlockingQueue 替代 CopyOnWriteArrayList，提升性能
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
public class ImTransportService {

    /** 待推送消息队列：userId -> 消息队列（使用 LinkedBlockingQueue 提升性能） */
    private final ConcurrentHashMap<String, LinkedBlockingQueue<Map<String, Object>>> pendingMessages = new ConcurrentHashMap<>();

    /** 长轮询等待队列：userId -> CountDownLatch */
    private final ConcurrentHashMap<String, LongPollingRequest> longPollingRequests = new ConcurrentHashMap<>();

    /** 长轮询超时时间（毫秒） */
    private static final long LONG_POLL_TIMEOUT_MS = 30 * 1000L;

    /** 长轮询最大等待时间（毫秒） */
    private static final long LONG_POLL_MAX_WAIT_MS = 30 * 1000L;

    /** 20260526-新增：每用户消息队列最大长度，防止内存泄漏 */
    private static final int MAX_QUEUE_SIZE_PER_USER = 100;

    /** 20260526-新增：清理任务执行器（定时清理超时请求） */
    private ScheduledExecutorService cleanupExecutor;

    /** 活跃长轮询数 */
    private final AtomicInteger activeLongPollCount = new AtomicInteger(0);

    /** 总推送消息计数 */
    private final AtomicInteger totalPushCount = new AtomicInteger(0);

    /** 20260526-新增：丢弃消息计数（队列满时） */
    private final AtomicInteger droppedMessageCount = new AtomicInteger(0);

    /**
     * 20260526-新增：初始化清理任务
     */
    @PostConstruct
    public void init() {
        cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "im-transport-cleanup");
            t.setDaemon(true);
            return t;
        });

        // 每 60 秒执行一次清理任务
        cleanupExecutor.scheduleAtFixedRate(this::cleanupStaleRequests, 60, 60, TimeUnit.SECONDS);
        log.info("[Transport] 初始化完成，清理任务已启动");
    }

    /**
     * 20260526-新增：关闭清理任务执行器
     */
    @PreDestroy
    public void shutdown() {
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
            log.info("[Transport] 清理任务执行器已关闭");
        }
    }

    /**
     * 20260526-新增：清理超时的长轮询请求
     * 防止客户端异常断开后请求残留导致内存泄漏
     * 20260526-修复：添加异常处理，防止清理任务异常导致定时任务终止
     */
    private void cleanupStaleRequests() {
        try {
            long now = System.currentTimeMillis();
            long staleThreshold = LONG_POLL_MAX_WAIT_MS + 5000; // 35秒未响应视为超时

            int cleanedCount = 0;
            Iterator<Map.Entry<String, LongPollingRequest>> iterator = longPollingRequests.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<String, LongPollingRequest> entry = iterator.next();
                LongPollingRequest request = entry.getValue();
                if (request.getElapsedMs() > staleThreshold) {
                    log.warn("[Transport] 清理超时长轮询请求: userId={}, elapsedMs={}",
                            entry.getKey(), request.getElapsedMs());
                    iterator.remove();
                    activeLongPollCount.decrementAndGet();
                    cleanedCount++;
                }
            }

            // 清理长时间无活动的空消息队列（超过10分钟无消息）
            cleanupEmptyQueues(now);

            if (cleanedCount > 0 || log.isDebugEnabled()) {
                log.debug("[Transport] 清理完成: 清理超时请求={}, 活跃长轮询={}, 待处理队列={}",
                        cleanedCount, activeLongPollCount.get(), longPollingRequests.size());
            }
        } catch (Exception e) {
            log.warn("[Transport] 清理请求时发生异常: {}", e.getMessage());
        }
    }

    /**
     * 20260526-新增：清理长时间无活动的空消息队列
     */
    private void cleanupEmptyQueues(long now) {
        int cleanedCount = 0;
        long inactiveThreshold = 10 * 60 * 1000L; // 10分钟无活动

        Iterator<Map.Entry<String, LinkedBlockingQueue<Map<String, Object>>>> iterator =
                pendingMessages.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, LinkedBlockingQueue<Map<String, Object>>> entry = iterator.next();
            LinkedBlockingQueue<Map<String, Object>> queue = entry.getValue();
            if (queue.isEmpty()) {
                // 队列为空，移除以释放内存
                if (pendingMessages.remove(entry.getKey(), queue)) {
                    cleanedCount++;
                }
            }
        }

        if (cleanedCount > 0) {
            log.debug("[Transport] 清理空消息队列: count={}, 剩余队列={}", cleanedCount, pendingMessages.size());
        }
    }

    // ========== 消息推送 ==========

    /**
     * 推送消息给用户（长轮询/轮询消费者调用）
     */
    public void sendToUser(Long userId, Object message) {
        String userIdStr = String.valueOf(userId);
        pushMessage(userIdStr, convertToMap(message));
    }

    /**
     * 推送消息给用户（内部方法）
     *
     * 20260526-修复：使用 LinkedBlockingQueue + 队列长度限制，防止内存泄漏
     */
    private void pushMessage(String userId, Map<String, Object> message) {
        // 获取或创建用户的待处理消息队列
        LinkedBlockingQueue<Map<String, Object>> queue =
                pendingMessages.computeIfAbsent(userId, k -> new LinkedBlockingQueue<>(MAX_QUEUE_SIZE_PER_USER));

        // 20260526-新增：队列满时移除最旧的消息
        if (queue.remainingCapacity() == 0) {
            queue.poll(); // 移除最旧的消息
            droppedMessageCount.incrementAndGet();
            log.warn("[Transport] 用户{}队列已满，丢弃最旧消息", userId);
        }

        // 添加消息到队列
        boolean added = queue.offer(message);
        if (added) {
            totalPushCount.incrementAndGet();
        } else {
            droppedMessageCount.incrementAndGet();
            log.warn("[Transport] 用户{}消息添加失败（队列已满）", userId);
        }

        // 如果有正在等待的长轮询，立即唤醒
        LongPollingRequest request = longPollingRequests.get(userId);
        if (request != null) {
            request.latch.countDown();
            log.debug("[Transport] 唤醒长轮询请求: userId={}", userId);
        }

        if (log.isDebugEnabled()) {
            log.debug("[Transport] 推送消息给用户{}，当前队列长度: {}, 丢弃总数: {}",
                    userId, queue.size(), droppedMessageCount.get());
        }
    }

    /**
     * 推送到群组（需要知道群成员，这里简化处理）
     */
    public void sendToGroup(String groupId, Object message) {
        log.info("[Transport] Send to group {}: {}", groupId, message);
    }

    /**
     * 推送消息到指定会话（群组广播）
     * 注意：实际需要查询群成员列表
     */
    public void pushMessageToGroup(String groupId, Map<String, Object> message) {
        log.debug("[Transport] 推送群组消息: groupId={}", groupId);
        // TODO: 实际实现需要查询群组成员，然后逐个推送
    }

    // ========== Long-polling ==========

    /**
     * 长轮询获取消息
     * - 有消息：立即返回
     * - 无消息：等待最多30秒
     * - 有新消息到达：立即返回
     *
     * 20260526-修复：使用 drainTo 批量获取消息，提升性能
     */
    public List<Map<String, Object>> longPoll(String userId, String lastMessageId) {
        String userIdStr = String.valueOf(userId);
        activeLongPollCount.incrementAndGet();

        try {
            // 先检查是否有待处理消息
            LinkedBlockingQueue<Map<String, Object>> queue = pendingMessages.get(userIdStr);
            List<Map<String, Object>> existingMessages = new ArrayList<>();

            if (queue != null && !queue.isEmpty()) {
                // 有待处理消息，使用 drainTo 批量获取
                queue.drainTo(existingMessages);
                log.debug("[Transport] 长轮询发现待处理消息 {} 条: userId={}", existingMessages.size(), userIdStr);
                return existingMessages;
            }

            // 无待处理消息，创建等待请求
            LongPollingRequest request = new LongPollingRequest(userIdStr);
            longPollingRequests.put(userIdStr, request);

            try {
                // 等待消息到达或超时
                boolean arrived = request.latch.await(LONG_POLL_MAX_WAIT_MS, TimeUnit.MILLISECONDS);

                if (arrived) {
                    // 有新消息到达
                    LinkedBlockingQueue<Map<String, Object>> newQueue = pendingMessages.get(userIdStr);
                    if (newQueue != null && !newQueue.isEmpty()) {
                        newQueue.drainTo(existingMessages);
                    }
                    log.debug("[Transport] 长轮询被消息唤醒: userId={}", userIdStr);
                } else {
                    // 超时，返回空
                    log.debug("[Transport] 长轮询超时: userId={}", userIdStr);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("[Transport] 长轮询被中断: userId={}", userIdStr);
            } finally {
                longPollingRequests.remove(userIdStr);
            }

            return existingMessages;
        } finally {
            activeLongPollCount.decrementAndGet();
        }
    }

    /**
     * 普通轮询获取消息
     * 立即返回，不等待
     *
     * 20260526-修复：使用 drainTo 批量获取消息
     */
    public List<Map<String, Object>> poll(String userId, String lastMessageId) {
        String userIdStr = String.valueOf(userId);
        LinkedBlockingQueue<Map<String, Object>> queue = pendingMessages.get(userIdStr);
        if (queue == null || queue.isEmpty()) {
            return List.of();
        }

        List<Map<String, Object>> messages = new ArrayList<>();
        queue.drainTo(messages);
        log.debug("[Transport] 普通轮询返回 {} 条消息: userId={}", messages.size(), userIdStr);
        return messages;
    }

    // ========== 状态查询 ==========

    public int getActiveLongPollCount() {
        return activeLongPollCount.get();
    }

    public int getWaitingUserCount() {
        return longPollingRequests.size();
    }

    public boolean hasUnreadPollMessages(String userId) {
        String userIdStr = String.valueOf(userId);
        LinkedBlockingQueue<Map<String, Object>> queue = pendingMessages.get(userIdStr);
        return queue != null && !queue.isEmpty();
    }

    public Map<String, Object> getStats() {
        return Map.of(
                "activeLongPoll", getActiveLongPollCount(),
                "waitingUsers", getWaitingUserCount(),
                "totalPushCount", totalPushCount.get(),
                "droppedMessageCount", droppedMessageCount.get(),
                "pendingQueues", pendingMessages.size()
        );
    }

    // ========== 长轮询请求封装 ==========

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

    // ========== 兼容旧方法 ==========

    /**
     * 推送到长轮询（FlowDataListenerService 需要的方法）
     */
    public void pushToLongPolling(String userId, Map<String, Object> message) {
        pushMessage(userId, message);
    }

    /**
     * 通用消息推送（Object版本）
     */
    public void pushMessage(String userId, Object message) {
        pushMessage(userId, convertToMap(message));
    }

    // ========== 工具方法 ==========

    private Map<String, Object> convertToMap(Object message) {
        if (message instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) message;
            return map;
        }
        // 简单转换
        return Map.of("message", String.valueOf(message));
    }

    /**
     * 清空用户的消息队列
     */
    public void clearUserMessages(String userId) {
        String userIdStr = String.valueOf(userId);
        LinkedBlockingQueue<Map<String, Object>> queue = pendingMessages.remove(userIdStr);
        if (queue != null) {
            log.debug("[Transport] 清空用户消息队列: userId={}, 数量={}", userIdStr, queue.size());
        }
    }

    /**
     * 获取用户待处理消息数
     */
    public int getUserPendingCount(String userId) {
        String userIdStr = String.valueOf(userId);
        LinkedBlockingQueue<Map<String, Object>> queue = pendingMessages.get(userIdStr);
        return queue != null ? queue.size() : 0;
    }
}
