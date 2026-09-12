package org.flowengine.infrastructure.im.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.config.ImRedisStreamConfig;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.lang.NonNull;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * IM消息消费服务
 *
 * <p>负责消费Redis Stream消息，支持：
 * <ul>
 *   <li>消费者组负载均衡</li>
 *   <li>消息确认机制（XACK）</li>
 *   <li>失败重试与死信处理</li>
 * </ul>
 *
 * <p><b>生命周期实现说明（重要）：</b>
 * 本类实现 {@link SmartLifecycle}，而不是用 {@code @PostConstruct} + {@code @PreDestroy}，
 * 原因是：Spring Data Redis 自 3.2 起 {@code LettuceConnectionFactory} 也实现 SmartLifecycle，
 * 默认 phase = Integer.MAX_VALUE - 1024。如果本 Consumer 不显式声明 phase，
 * 它会在 Lettuce 之后被关闭，导致关闭过程中 Lettuce 已 STOPPED，但消费者线程还在跑
 * （Lettuce 阻塞读无法被 ExecutorService.shutdownNow() 打断），
 * 进而抛 "LettuceConnectionFactory has been STOPPED" 异常。
 * <p>
 * 本类将 phase 设为 {@code Integer.MIN_VALUE + 1024}，远早于 Lettuce，确保：
 * <ol>
 *   <li>启动时：本 Consumer.start() 在 Lettuce STARTED 之后才执行，避免启动期连接未就绪</li>
 *   <li>关闭时：本 Consumer.stop() 在 Lettuce STOPPED 之前完成，并通过 thread.interrupt()
 *       打断 Lettuce 阻塞读，使其抛 InterruptedException，循环干净退出</li>
 * </ol>
 *
 * @author 陈伟华
 * @note 20260807-新增，基于Redis Stream的消息消费服务；同次调整 - 改用 SmartLifecycle 避免关闭阶段连接工厂 STOPPED 异常
 */
@Slf4j
@Service
// 与 ImRedisStreamConfig 保持一致：仅当启用 Redis Stream 时才注册，避免 imStreamTemplate Bean 缺失导致启动失败
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 不支持 XREADGROUP/XADD 等 Stream 命令，必须保持 stream-enabled=false。
//   等 Redis 升级到 5.0+ 后再打开，开关位置：ruoyi-admin/src/main/resources/application.yml → flowengine.im.stream-enabled
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
public class ImMessageConsumer implements SmartLifecycle {

    /**
     * SmartLifecycle 阶段优先级：必须远小于 LettuceConnectionFactory 的 phase。
     * LettuceConnectionFactory 默认 phase = Integer.MAX_VALUE - 1024。
     * 我们取一个远小于它的值，保证本 Consumer 在 Lettuce 关闭前停止所有阻塞读，
     * 彻底规避 "LettuceConnectionFactory has been STOPPED" 异常。
     */
    private static final int LIFECYCLE_PHASE = Integer.MIN_VALUE + 1024;

    // ==================== 配置常量 ====================

    private static final String CONSUMER_PREFIX = "consumer-";
    private static final int BATCH_SIZE = 10;
    private static final long BLOCK_TIMEOUT_MS = 3000;
    private static final int CONSUMER_THREAD_CORE = 2;
    private static final int CONSUMER_THREAD_MAX = 10;
    private static final int CONSUMER_QUEUE_CAPACITY = 1000;

    // ==================== 状态变量 ====================

    private final RedisTemplate<String, String> streamTemplate;
    private final ImStreamProducerService streamProducer;
    private final ImMessageRetryService retryService;
    private final ImSseService sseService;
    private final ObjectMapper objectMapper;

    private final String consumerInstanceId;

    /** 业务运行标志：false 时消费者循环退出。 */
    private final AtomicBoolean running = new AtomicBoolean(true);

    /** SmartLifecycle 启动标志：与 running 解耦，避免歧义。 */
    private final AtomicBoolean started = new AtomicBoolean(false);

    /** 通用任务执行器（用于 triggerConsume / 重试等）。 */
    private ExecutorService consumerExecutor;

    /** 每个 stream 一个独立单线程执行器。 */
    private final Map<String, ExecutorService> streamConsumers = new ConcurrentHashMap<>();

    /**
     * 每个 stream 对应的消费线程引用，用于在 stop() 中通过 {@code thread.interrupt()}
     * 打断 Lettuce 阻塞读。
     * <p>
     * <b>关键：</b>Lettuce 的 XREAD block 调用无法被 ExecutorService.shutdownNow() 中断，
     * 必须在 thread 上显式调用 interrupt()，Lettuce 才会抛 RedisCommandInterruptedException，
     * 消费循环才能跳出。
     */
    private final Map<String, Thread> consumerThreads = new ConcurrentHashMap<>();

    // ==================== 统计计数器 ====================

    private static final AtomicLong totalConsumed = new AtomicLong(0);
    private static final AtomicLong totalSuccess = new AtomicLong(0);
    private static final AtomicLong totalFailed = new AtomicLong(0);
    private static final AtomicLong totalAcked = new AtomicLong(0);

    // ==================== 构造函数 ====================

    public ImMessageConsumer(
            @Qualifier("imStreamTemplate") RedisTemplate<String, String> streamTemplate,
            ImStreamProducerService streamProducer,
            ImMessageRetryService retryService,
            ImSseService sseService) {
        this.streamTemplate = streamTemplate;
        this.streamProducer = streamProducer;
        this.retryService = retryService;
        this.sseService = sseService;
        this.objectMapper = new ObjectMapper();
        this.consumerInstanceId = CONSUMER_PREFIX + UUID.randomUUID().toString().substring(0, 8);

        log.info("[IM-Consumer] 初始化消息消费服务: consumerId={}", consumerInstanceId);
    }

    // ==================== 生命周期管理 ====================

    /**
     * 仅初始化通用任务执行器；具体的 stream 消费线程由 SmartLifecycle.start() 启动。
     */
    @PostConstruct
    public void init() {
        consumerExecutor = new ThreadPoolExecutor(
                CONSUMER_THREAD_CORE,
                CONSUMER_THREAD_MAX,
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(CONSUMER_QUEUE_CAPACITY),
                new ThreadFactory() {
                    private int n = 0;
                    @Override
                    public Thread newThread(@NonNull Runnable r) {
                        Thread t = new Thread(r, "im-consumer-" + (++n));
                        t.setDaemon(true);
                        return t;
                    }
                },
                new ThreadPoolExecutor.AbortPolicy()
        );

        log.info("[IM-Consumer] 通用任务执行器初始化完成: coreSize={}, maxSize={}, reject=Abort",
                CONSUMER_THREAD_CORE, CONSUMER_THREAD_MAX);
    }

    // ---------- SmartLifecycle ----------

    @Override
    public void start() {
        if (!started.compareAndSet(false, true)) {
            return;
        }
        log.info("[IM-Consumer] SmartLifecycle.start() phase={} 启动各 Stream 消费者线程...", LIFECYCLE_PHASE);
        try {
            startStreamConsumer(ImRedisStreamConfig.STREAM_MSG_SEND, ImRedisStreamConfig.GROUP_MSG_SEND);
            startStreamConsumer(ImRedisStreamConfig.STREAM_MSG_PUSH, ImRedisStreamConfig.GROUP_MSG_PUSH);
            startStreamConsumer(ImRedisStreamConfig.STREAM_MSG_OFFLINE, ImRedisStreamConfig.GROUP_MSG_OFFLINE);
            log.info("[IM-Consumer] SmartLifecycle.start() 启动完成: streams={}", streamConsumers.size());
        } catch (Exception e) {
            log.error("[IM-Consumer] SmartLifecycle.start() 失败: {}", e.getMessage(), e);
            started.set(false);
            throw e;
        }
    }

    @Override
    public void stop() {
        if (!started.compareAndSet(true, false)) {
            return;
        }
        log.info("[IM-Consumer] SmartLifecycle.stop() phase={} 开始停止消费线程（必须在 Lettuce 关闭前完成）...",
                LIFECYCLE_PHASE);

        // 1. 翻转业务运行标志 → 阻塞读返回后 while 立即退出
        running.set(false);

        // 2. 显式 interrupt 每个消费线程，打断 Lettuce 阻塞读
        consumerThreads.forEach((streamKey, thread) -> {
            log.info("[IM-Consumer] 中断消费线程: stream={}, thread={}", streamKey, thread.getName());
            thread.interrupt();
        });

        // 3. shutdownNow 让尚未开始的任务不再执行
        streamConsumers.values().forEach(ExecutorService::shutdownNow);

        // 4. 等待每个 stream 线程退出（BLOCK_TIMEOUT_MS + 2s 缓冲）
        streamConsumers.forEach((streamKey, exec) -> {
            try {
                if (!exec.awaitTermination(BLOCK_TIMEOUT_MS + 2000, TimeUnit.MILLISECONDS)) {
                    log.warn("[IM-Consumer] 消费线程未在 {} ms 内退出: stream={}",
                            BLOCK_TIMEOUT_MS + 2000, streamKey);
                }
            } catch (InterruptedException e) {
                exec.shutdownNow();
                Thread.currentThread().interrupt();
            }
        });

        // 5. 关闭通用任务执行器
        if (consumerExecutor != null) {
            consumerExecutor.shutdown();
            try {
                if (!consumerExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                    consumerExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                consumerExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        log.info("[IM-Consumer] SmartLifecycle.stop() 完成，所有消费线程已退出");
    }

    @Override
    public boolean isRunning() {
        return started.get();
    }

    @Override
    public int getPhase() {
        return LIFECYCLE_PHASE;
    }

    @Override
    public boolean isAutoStartup() {
        return true;
    }

    /**
     * 兜底关闭：如果某些容器不调用 SmartLifecycle.stop()，
     * 至少在 Bean 销毁时尝试停一次，避免泄露线程。
     */
    @PreDestroy
    public void shutdown() {
        if (started.get()) {
            log.warn("[IM-Consumer] @PreDestroy 兜底关闭（SmartLifecycle.stop 应已执行）");
            stop();
        }
    }

    // ==================== 公共接口 ====================

    public ConsumerStatistics getStatistics() {
        return new ConsumerStatistics(
                totalConsumed.get(),
                totalSuccess.get(),
                totalFailed.get(),
                totalAcked.get(),
                consumerInstanceId
        );
    }

    public void resetStatistics() {
        totalConsumed.set(0);
        totalSuccess.set(0);
        totalFailed.set(0);
        totalAcked.set(0);
        log.info("[IM-Consumer] 统计计数器已重置");
    }

    public boolean isHealthy() {
        return running.get() && streamConsumers.values().stream()
                .noneMatch(exec -> exec.isShutdown() || exec.isTerminated());
    }

    public void triggerConsume(String streamKey, String groupName) {
        consumerExecutor.submit(() -> {
            try {
                consumeFromStream(streamKey, groupName);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    // ==================== 内部方法 ====================

    /**
     * 启动指定Stream的消费者
     */
    private void startStreamConsumer(String streamKey, String groupName) {
        ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "stream-consumer-" + streamKey);
            t.setDaemon(true);
            return t;
        });
        streamConsumers.put(streamKey, executor);

        executor.submit(() -> {
            // 关键：保存当前线程引用，便于 SmartLifecycle.stop() 中通过 interrupt() 打断阻塞读
            Thread currentThread = Thread.currentThread();
            consumerThreads.put(streamKey, currentThread);
            try {
                while (running.get()) {
                    try {
                        consumeFromStream(streamKey, groupName);
                    } catch (org.springframework.dao.DataAccessException e) {
                        // Redis 访问失败：判断根因是不是连接被 STOPPED。
                        // 是的话属于关闭阶段的正常退出路径；其他 Redis 故障必须 ERROR 上报。
                        if (isConnectionStopped(e)) {
                            log.warn("[IM-Consumer] Redis 连接已被容器关闭，退出消费循环: stream={}, cause={}",
                                    streamKey, e.getMessage());
                            running.set(false);
                            break;
                        }
                        log.error("[IM-Consumer] Stream消费异常（Redis 访问失败）: stream={}, error={}",
                                streamKey, e.getMessage(), e);
                        sleep(1000);
                    } catch (InterruptedException e) {
                        // 阻塞读被 interrupt 打断 → 容器正在关闭，立刻退出循环
                        Thread.currentThread().interrupt();
                        log.info("[IM-Consumer] 消费线程被中断，退出循环: stream={}", streamKey);
                        break;
                    } catch (Exception e) {
                        log.error("[IM-Consumer] Stream消费异常: stream={}, error={}",
                                streamKey, e.getMessage(), e);
                        sleep(1000);
                    }
                }
            } finally {
                consumerThreads.remove(streamKey);
                log.info("[IM-Consumer] Stream消费者线程已退出: stream={}", streamKey);
            }
        });

        log.info("[IM-Consumer] 启动Stream消费者: stream={}, group={}", streamKey, groupName);
    }

    /**
     * 判断异常链中是否包含 "LettuceConnectionFactory has been STOPPED"
     */
    private boolean isConnectionStopped(Throwable t) {
        Throwable cur = t;
        while (cur != null) {
            String msg = cur.getMessage();
            if (msg != null && msg.contains("STOPPED")) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }

    /**
     * 从指定Stream消费消息
     *
     * @throws InterruptedException 阻塞读被 interrupt 打断时抛出
     */
    private void consumeFromStream(String streamKey, String groupName) throws InterruptedException {
        if (!running.get()) {
            return;
        }

        StreamOperations<String, String, String> ops = streamTemplate.opsForStream();

        // 阻塞读（Redis XREAD BLOCK）—— Lettuce 在 interrupt 后会抛 RedisCommandInterruptedException
        List<MapRecord<String, String, String>> records = ops.read(
                Consumer.from(groupName, consumerInstanceId),
                StreamReadOptions.empty()
                        .count(BATCH_SIZE)
                        .block(Duration.ofMillis(BLOCK_TIMEOUT_MS)),
                StreamOffset.create(streamKey, ReadOffset.lastConsumed())
        );

        // 阻塞读返回后再次检查状态，避免关闭过程中继续处理
        if (!running.get()) {
            return;
        }

        if (records == null || records.isEmpty()) {
            return;
        }

        log.debug("[IM-Consumer] 拉取到消息: stream={}, count={}", streamKey, records.size());
        totalConsumed.addAndGet(records.size());

        // 处理每条消息
        List<RecordId> successIds = new ArrayList<>();
        List<MapRecord<String, String, String>> failedRecords = new ArrayList<>();

        for (MapRecord<String, String, String> record : records) {
            try {
                processMessage(record);
                successIds.add(record.getId());
                totalSuccess.incrementAndGet();
            } catch (Exception e) {
                log.error("[IM-Consumer] 处理消息失败: recordId={}, error={}",
                        record.getId(), e.getMessage(), e);
                failedRecords.add(record);
                totalFailed.incrementAndGet();
            }
        }

        // 批量确认已成功处理的消息
        if (!successIds.isEmpty()) {
            String[] ids = successIds.stream()
                    .map(RecordId::getValue)
                    .toArray(String[]::new);
            acknowledgeMessages(streamKey, groupName, ids);
        }

        // 处理失败的消息 - 放入重试队列
        for (MapRecord<String, String, String> record : failedRecords) {
            handleFailedMessage(record, streamKey);
        }
    }

    /**
     * 处理单条消息
     */
    private void processMessage(MapRecord<String, String, String> record) {
        Map<String, String> value = record.getValue();
        String msgId = value.get("msgId");
        String content = value.get("content");
        String toUserId = value.get("toUserId");

        log.debug("[IM-Consumer] 处理消息: recordId={}, msgId={}, toUserId={}",
                record.getId(), msgId, toUserId);
        processBusinessLogic(msgId, content, toUserId, value);
    }

    /**
     * 处理业务逻辑（消费消息后实际推送到 SSE）
     */
    protected void processBusinessLogic(String msgId, String content, String toUserId, Map<String, String> headers) {
        try {
            String fromUserId = headers.get("fromUserId");
            String fromUsername = headers.getOrDefault("fromUsername", "系统消息");
            String fromAvatar = headers.getOrDefault("fromAvatar", "");
            String contentType = headers.getOrDefault("contentType", "1");
            String cid = headers.getOrDefault("cid", msgId);
            String type = headers.getOrDefault("type", "SINGLE");
            String groupId = headers.get("groupId");

            Long timestamp = System.currentTimeMillis();
            Long fromId = fromUserId != null ? Long.parseLong(fromUserId) : 0L;

            if ("GROUP".equals(type) && groupId != null) {
                sseService.pushGroupMessage(groupId, fromId, fromUsername, fromAvatar,
                        content, contentType, cid, timestamp);
                log.info("[IM-Consumer] 群聊消息推送成功: groupId={}, msgId={}", groupId, msgId);
            } else {
                sseService.pushFriendMessage(fromId, fromUsername, fromAvatar,
                        toUserId, content, contentType, cid, timestamp);
                log.info("[IM-Consumer] 单聊消息推送成功: toUserId={}, msgId={}", toUserId, msgId);
            }
        } catch (Exception e) {
            log.error("[IM-Consumer] SSE推送失败: msgId={}, toUserId={}, error={}",
                    msgId, toUserId, e.getMessage(), e);
            throw new RuntimeException("SSE推送失败", e);
        }
    }

    /**
     * 处理失败的消息
     */
    private void handleFailedMessage(MapRecord<String, String, String> record, String streamKey) {
        Map<String, String> value = record.getValue();
        String msgId = value.get("msgId");
        String content = value.get("content");
        String toUserId = value.get("toUserId");

        if (msgId == null || toUserId == null) {
            log.warn("[IM-Consumer] 消息格式不完整，直接移入DLQ: recordId={}", record.getId());
            moveToDeadLetterQueue(record, "INVALID_MESSAGE_FORMAT");
            acknowledgeMessages(streamKey, getGroupForStream(streamKey), record.getId().getValue());
            return;
        }

        boolean added = retryService.addToRetryQueue(msgId, content, toUserId);
        if (added) {
            log.info("[IM-Consumer] 消息已加入重试队列: msgId={}, toUserId={}", msgId, toUserId);
        } else {
            log.error("[IM-Consumer] 添加到重试队列失败，移入死信: msgId={}", msgId);
            moveToDeadLetterQueue(record, "RETRY_QUEUE_FULL");
        }

        acknowledgeMessages(streamKey, getGroupForStream(streamKey), record.getId().getValue());
    }

    /**
     * 批量确认消息
     */
    private void acknowledgeMessages(String streamKey, String groupName, String... messageIds) {
        if (messageIds == null || messageIds.length == 0) {
            return;
        }

        try {
            Long acked = streamTemplate.opsForStream()
                    .acknowledge(streamKey, groupName, messageIds);
            totalAcked.addAndGet(acked != null ? acked : 0);
            log.debug("[IM-Consumer] 确认消息: stream={}, count={}", streamKey, messageIds.length);
        } catch (Exception e) {
            log.error("[IM-Consumer] 确认消息失败: stream={}, error={}", streamKey, e.getMessage(), e);
        }
    }

    /**
     * 移动消息到死信队列
     */
    private void moveToDeadLetterQueue(MapRecord<String, String, String> record, String reason) {
        try {
            Map<String, String> value = new HashMap<>(record.getValue());
            value.put("_dlq_reason", reason);
            value.put("_dlq_time", String.valueOf(System.currentTimeMillis()));
            value.put("_dlq_stream", record.getStream());
            value.put("_dlq_record_id", record.getId().getValue());

            MapRecord<String, String, String> dlqRecord = MapRecord.create(ImRedisStreamConfig.STREAM_MSG_DLQ, value);
            streamTemplate.opsForStream().add(dlqRecord);

            log.info("[IM-Consumer] 消息已移入死信队列: recordId={}, reason={}", record.getId(), reason);
        } catch (Exception e) {
            log.error("[IM-Consumer] 移入死信队列失败: recordId={}, error={}", record.getId(), e.getMessage(), e);
        }
    }

    private String getGroupForStream(String streamKey) {
        return switch (streamKey) {
            case ImRedisStreamConfig.STREAM_MSG_SEND -> ImRedisStreamConfig.GROUP_MSG_SEND;
            case ImRedisStreamConfig.STREAM_MSG_PUSH -> ImRedisStreamConfig.GROUP_MSG_PUSH;
            case ImRedisStreamConfig.STREAM_MSG_OFFLINE -> ImRedisStreamConfig.GROUP_MSG_OFFLINE;
            default -> "default-group";
        };
    }

    private void sleep(long millis) {
        try {
            // 退避等待：可中断，避免裸 Thread.sleep 语义不清
            java.util.concurrent.TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ==================== 定时任务 ====================

    @Scheduled(fixedDelay = 30000)
    public void healthCheck() {
        if (!running.get()) {
            return;
        }
        boolean healthy = isHealthy();
        if (!healthy) {
            log.warn("[IM-Consumer] 健康检查警告: consumerId={}, healthy={}", consumerInstanceId, healthy);
        }
    }

    @Scheduled(fixedDelay = 300000)
    public void logStatistics() {
        if (!running.get()) {
            return;
        }
        ConsumerStatistics stats = getStatistics();
        log.info("[IM-Consumer] 消费统计: consumerId={}, consumed={}, success={}, failed={}, acked={}",
                stats.consumerId(), stats.totalConsumed(), stats.totalSuccess(),
                stats.totalFailed(), stats.totalAcked());
    }

    // ==================== 统计信息 ====================

    public record ConsumerStatistics(
            long totalConsumed,
            long totalSuccess,
            long totalFailed,
            long totalAcked,
            String consumerId
    ) {}
}
