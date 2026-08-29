package org.flowengine.common.websocket.queue;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.concurrent.*;

/**
 * WebSocket 消息发送队列
 * 20250515-陈伟华-新增：防止消息丢失，提高发送可靠性
 * 
 * 功能说明：
 * 1. 异步发送消息，不阻塞业务线程
 * 2. 消息队列缓存，防止瞬时高并发丢消息
 * 3. 发送失败自动重试
 * 4. 背压控制，防止内存溢出
 *
 * @author ChenWeihua
 */
@Slf4j
public class WebSocketMessageQueue {

    /** 每个会话的消息队列 */
    private static final ConcurrentHashMap<String, BlockingQueue<MessageTask>> SESSION_QUEUES = new ConcurrentHashMap<>();

    /** 消息发送线程池（虚拟线程） */
    private static final ExecutorService EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    /** 每个会话的队列容量 */
    private static final int QUEUE_CAPACITY = 1000;

    /** 消息任务 */
    @Data
    private static class MessageTask {
        private final WebSocketSession session;
        private final WebSocketMessage<?> message;
        private final int retryCount;
        private final long timestamp;

        public MessageTask(WebSocketSession session, WebSocketMessage<?> message) {
            this.session = session;
            this.message = message;
            this.retryCount = 0;
            this.timestamp = System.currentTimeMillis();
        }

        public MessageTask(WebSocketSession session, WebSocketMessage<?> message, int retryCount) {
            this.session = session;
            this.message = message;
            this.retryCount = retryCount;
            this.timestamp = System.currentTimeMillis();
        }
    }

    /**
     * 异步发送消息
     */
    public static void sendAsync(WebSocketSession session, WebSocketMessage<?> message) {
        if (session == null || message == null) {
            return;
        }

        String sessionId = session.getId();
        BlockingQueue<MessageTask> queue = SESSION_QUEUES.computeIfAbsent(sessionId, k -> {
            BlockingQueue<MessageTask> q = new LinkedBlockingQueue<>(QUEUE_CAPACITY);
            // 启动消费者线程
            EXECUTOR.submit(() -> processQueue(sessionId, q));
            return q;
        });

        MessageTask task = new MessageTask(session, message);
        if (!queue.offer(task)) {
            log.warn("[Queue] 消息队列已满，丢弃消息: sessionId={}, queueSize={}", sessionId, queue.size());
        }
    }

    /**
     * 处理队列中的消息
     */
    private static void processQueue(String sessionId, BlockingQueue<MessageTask> queue) {
        log.debug("[Queue] 启动消息发送线程: sessionId={}", sessionId);

        while (true) {
            try {
                MessageTask task = queue.poll(60, TimeUnit.SECONDS);
                if (task == null) {
                    // 60 秒无消息，检查会话是否还存在
                    if (!SESSION_QUEUES.containsKey(sessionId)) {
                        log.debug("[Queue] 会话已移除，退出发送线程: sessionId={}", sessionId);
                        break;
                    }
                    continue;
                }

                // 检查会话是否有效
                if (!task.getSession().isOpen()) {
                    log.warn("[Queue] 会话已关闭，丢弃消息: sessionId={}", sessionId);
                    removeQueue(sessionId);
                    break;
                }

                // 检查消息是否过期（超过 30 秒）
                if (System.currentTimeMillis() - task.getTimestamp() > 30000) {
                    log.warn("[Queue] 消息已过期，丢弃: sessionId={}, age={}ms", 
                            sessionId, System.currentTimeMillis() - task.getTimestamp());
                    continue;
                }

                // 发送消息
                boolean success = sendMessageSync(task);
                if (!success && task.getRetryCount() < 3) {
                    // 重试
                    MessageTask retryTask = new MessageTask(
                            task.getSession(), 
                            task.getMessage(), 
                            task.getRetryCount() + 1
                    );
                    queue.offer(retryTask);
                    log.debug("[Queue] 消息发送失败，加入重试队列: sessionId={}, retryCount={}", 
                            sessionId, retryTask.getRetryCount());
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("[Queue] 发送线程被中断: sessionId={}", sessionId);
                break;
            } catch (Exception e) {
                log.error("[Queue] 处理消息异常: sessionId={}", sessionId, e);
            }
        }

        log.debug("[Queue] 消息发送线程退出: sessionId={}", sessionId);
    }

    /**
     * 同步发送消息
     */
    private static boolean sendMessageSync(MessageTask task) {
        try {
            synchronized (task.getSession()) {
                if (task.getSession().isOpen()) {
                    task.getSession().sendMessage(task.getMessage());
                    return true;
                }
            }
        } catch (Exception e) {
            log.warn("[Queue] 发送消息失败: sessionId={}, error={}", 
                    task.getSession().getId(), e.getMessage());
        }
        return false;
    }

    /**
     * 移除会话队列
     */
    public static void removeQueue(String sessionId) {
        BlockingQueue<MessageTask> queue = SESSION_QUEUES.remove(sessionId);
        if (queue != null) {
            log.debug("[Queue] 移除消息队列: sessionId={}, remainingMessages={}", sessionId, queue.size());
        }
    }

    /**
     * 获取队列统计信息
     */
    public static String getStats() {
        int totalQueues = SESSION_QUEUES.size();
        int totalMessages = SESSION_QUEUES.values().stream()
                .mapToInt(BlockingQueue::size)
                .sum();
        return String.format("queues=%d, pendingMessages=%d", totalQueues, totalMessages);
    }
}
