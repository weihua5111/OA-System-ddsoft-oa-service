package org.flowengine.infrastructure.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.service.ImStreamProducerService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * IM消息重试服务
 * <p>
 * 使用Redis Sorted Set实现消息重试队列，支持指数退避策略。
 * <p>
 * 重试间隔序列: 1s, 5s, 15s, 30s, 60s
 * 最大重试次数: 5次
 * 超过最大次数移入死信队列
 *
 * @author 陈伟华
 * @note 20260807-新增，基于Redis Sorted Set的消息重试补偿机制
 */
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 不支持 Stream 命令，必须保持 stream-enabled=false。
//   等 Redis 升级到 5.0+ 后再打开，开关位置：ruoyi-admin/src/main/resources/application.yml → flowengine.im.stream-enabled
@Slf4j
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
@Service
public class ImMessageRetryService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final ImStreamProducerService streamProducer;
    private final ApplicationContext applicationContext;

    // ==================== Redis Key 常量 ====================

    /** 消息重试队列Key */
    private static final String RETRY_QUEUE_KEY = "im:retry:messages";

    /** 死信队列Key */
    private static final String DLQ_QUEUE_KEY = "im:dlq:messages";

    /** 重试次数Hash Key */
    private static final String RETRY_COUNT_KEY = "im:retry:count:";

    /** 消息内容Hash Key */
    private static final String MSG_CONTENT_KEY = "im:retry:content:";

    // ==================== 重试策略常量 ====================

    /** 重试间隔序列(毫秒): 1s, 5s, 15s, 30s, 60s */
    private static final long[] RETRY_DELAYS = {1000L, 5000L, 15000L, 30000L, 60000L};

    /** 最大重试次数 */
    private static final int MAX_RETRY_COUNT = 5;

    // ==================== 统计计数器 ====================

    private static final AtomicLong totalRetryCount = new AtomicLong(0);
    private static final AtomicLong successCount = new AtomicLong(0);
    private static final AtomicLong dlqCount = new AtomicLong(0);
    private static final AtomicLong failCount = new AtomicLong(0);

    // ==================== 构造函数 ====================

    public ImMessageRetryService(
            @Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate,
            ImStreamProducerService streamProducer,
            ApplicationContext applicationContext) {
        this.redisTemplate = redisTemplate;
        this.streamProducer = streamProducer;
        this.applicationContext = applicationContext;
    }

    /**
     * 添加消息到重试队列
     *
     * @param msgId    消息ID
     * @param content  消息内容
     * @param toUserId 目标用户ID
     * @return 是否成功添加
     */
    public boolean addToRetryQueue(String msgId, String content, String toUserId) {
        return addToRetryQueue(msgId, content, toUserId, 0);
    }

    /**
     * 添加消息到重试队列
     *
     * @param msgId       消息ID
     * @param content     消息内容
     * @param toUserId    目标用户ID
     * @param currentRetry 当前重试次数
     * @return 是否成功添加
     */
    public boolean addToRetryQueue(String msgId, String content, String toUserId, int currentRetry) {
        try {
            String retryKey = buildRetryKey(msgId);
            String contentKey = buildContentKey(msgId);

            // 计算下一次重试时间（指数退避）
            long delayMs = getRetryDelay(currentRetry);
            long retryTime = System.currentTimeMillis() + delayMs;

            // 存储消息内容
            MessageRetryPayload payload = new MessageRetryPayload(msgId, content, toUserId, currentRetry + 1, System.currentTimeMillis());
            redisTemplate.opsForValue().set(contentKey, payload, 1, TimeUnit.HOURS);

            // 添加到Sorted Set，score为重试时间戳
            redisTemplate.opsForZSet().add(RETRY_QUEUE_KEY, retryKey, retryTime);

            // 记录重试计数
            redisTemplate.opsForValue().increment(RETRY_COUNT_KEY + msgId);

            log.info("[IM-Retry] 添加消息到重试队列: msgId={}, toUserId={}, retryCount={}, delayMs={}, retryTime={}",
                    msgId, toUserId, currentRetry + 1, delayMs, retryTime);
            return true;

        } catch (Exception e) {
            log.error("[IM-Retry] 添加消息到重试队列失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 从重试队列移除消息（重试成功后调用）
     *
     * @param msgId 消息ID
     */
    public void removeFromRetryQueue(String msgId) {
        try {
            String retryKey = buildRetryKey(msgId);
            redisTemplate.opsForZSet().remove(RETRY_QUEUE_KEY, retryKey);
            redisTemplate.delete(RETRY_COUNT_KEY + msgId);
            redisTemplate.delete(buildContentKey(msgId));
            log.debug("[IM-Retry] 从重试队列移除消息: msgId={}", msgId);
        } catch (Exception e) {
            log.warn("[IM-Retry] 从重试队列移除消息失败: msgId={}, error={}", msgId, e.getMessage());
        }
    }

    /**
     * 获取消息当前重试次数
     *
     * @param msgId 消息ID
     * @return 重试次数
     */
    public int getRetryCount(String msgId) {
        try {
            Object count = redisTemplate.opsForValue().get(RETRY_COUNT_KEY + msgId);
            if (count != null) {
                return Integer.parseInt(count.toString());
            }
        } catch (Exception e) {
            log.warn("[IM-Retry] 获取重试次数失败: msgId={}, error={}", msgId, e.getMessage());
        }
        return 0;
    }

    /**
     * 获取重试队列当前大小
     *
     * @return 队列大小
     */
    public long getRetryQueueSize() {
        try {
            Long size = redisTemplate.opsForZSet().size(RETRY_QUEUE_KEY);
            return size != null ? size : 0;
        } catch (Exception e) {
            log.warn("[IM-Retry] 获取重试队列大小失败: error={}", e.getMessage());
            return 0;
        }
    }

    /**
     * 获取死信队列当前大小
     *
     * @return 死信队列大小
     */
    public long getDlqQueueSize() {
        try {
            Long size = redisTemplate.opsForZSet().size(DLQ_QUEUE_KEY);
            return size != null ? size : 0;
        } catch (Exception e) {
            log.warn("[IM-Retry] 获取死信队列大小失败: error={}", e.getMessage());
            return 0;
        }
    }

    /**
     * 获取重试统计信息
     *
     * @return 统计信息Map
     */
    public RetryStatistics getStatistics() {
        return new RetryStatistics(
                totalRetryCount.get(),
                successCount.get(),
                failCount.get(),
                dlqCount.get(),
                getRetryQueueSize(),
                getDlqQueueSize()
        );
    }

    /**
     * 重置统计计数器
     */
    public void resetStatistics() {
        totalRetryCount.set(0);
        successCount.set(0);
        failCount.set(0);
        dlqCount.set(0);
        log.info("[IM-Retry] 统计计数器已重置");
    }

    // ==================== 定时任务 ====================

    /**
     * 定时扫描重试队列（每5秒执行一次）
     * <p>
     * 扫描Sorted Set中score <= 当前时间戳的消息进行重试
     */
    @Scheduled(fixedDelay = 5000)
    public void scanAndRetryMessages() {
        try {
            long now = System.currentTimeMillis();

            // 获取所有已到期的重试消息
            Set<ZSetOperations.TypedTuple<Object>> dueMessages = redisTemplate.opsForZSet()
                    .rangeByScoreWithScores(RETRY_QUEUE_KEY, 0, now, 0, 100);

            if (dueMessages == null || dueMessages.isEmpty()) {
                return;
            }

            log.debug("[IM-Retry] 扫描到{}条待重试消息", dueMessages.size());

            for (ZSetOperations.TypedTuple<Object> tuple : dueMessages) {
                String retryKey = (String) tuple.getValue();
                if (retryKey == null) continue;

                String msgId = extractMsgId(retryKey);
                if (msgId == null) continue;

                processRetryMessage(msgId);
            }

        } catch (Exception e) {
            log.error("[IM-Retry] 扫描重试队列异常: error={}", e.getMessage(), e);
        }
    }

    /**
     * 处理单条重试消息
     */
    private void processRetryMessage(String msgId) {
        try {
            // 获取消息内容
            String contentKey = buildContentKey(msgId);
            MessageRetryPayload payload = (MessageRetryPayload) redisTemplate.opsForValue().get(contentKey);

            if (payload == null) {
                log.warn("[IM-Retry] 消息内容已过期，移除: msgId={}", msgId);
                removeFromRetryQueue(msgId);
                return;
            }

            // 获取当前重试次数
            int currentRetry = payload.getRetryCount();

            // 检查是否超过最大重试次数
            if (currentRetry >= MAX_RETRY_COUNT) {
                log.warn("[IM-Retry] 消息超过最大重试次数，移入死信队列: msgId={}, retryCount={}",
                        msgId, currentRetry);
                moveToDlq(payload);
                removeFromRetryQueue(msgId);
                dlqCount.incrementAndGet();
                return;
            }

            // 执行重试
            totalRetryCount.incrementAndGet();
            ImMessageRetryHandler handler = applicationContext.getBean(ImMessageRetryHandler.class);
            boolean retrySuccess = handler.handleRetry(payload);

            if (retrySuccess) {
                log.info("[IM-Retry] 消息重试成功: msgId={}, toUserId={}, retryCount={}",
                        msgId, payload.getToUserId(), currentRetry);
                successCount.incrementAndGet();
                removeFromRetryQueue(msgId);
            } else {
                log.warn("[IM-Retry] 消息重试失败，等待下次重试: msgId={}, retryCount={}",
                        msgId, currentRetry);
                failCount.incrementAndGet();
                // 重新添加到重试队列
                addToRetryQueue(msgId, payload.getContent(), payload.getToUserId(), currentRetry);
            }

        } catch (Exception e) {
            log.error("[IM-Retry] 处理重试消息异常: msgId={}, error={}", msgId, e.getMessage(), e);
            failCount.incrementAndGet();
        }
    }

    /**
     * 移动消息到死信队列
     */
    private void moveToDlq(MessageRetryPayload payload) {
        try {
            String dlqKey = "dlq:" + payload.getMsgId();
            long dlqTime = System.currentTimeMillis();

            // 添加到死信Sorted Set
            redisTemplate.opsForZSet().add(DLQ_QUEUE_KEY, dlqKey, dlqTime);

            // 存储死信消息内容
            String dlqContentKey = "im:dlq:content:" + payload.getMsgId();
            redisTemplate.opsForValue().set(dlqContentKey, payload, 30, TimeUnit.DAYS);

            // 发送死信消息到Stream DLQ
            streamProducer.sendToDeadLetterQueue(payload.getMsgId(), payload.getContent(),
                    "MAX_RETRY_EXCEEDED", payload.getRetryCount());

            log.info("[IM-Retry] 消息已移入死信队列: msgId={}, toUserId={}, reason=MAX_RETRY_EXCEEDED",
                    payload.getMsgId(), payload.getToUserId());

        } catch (Exception e) {
            log.error("[IM-Retry] 移动消息到死信队列失败: msgId={}, error={}",
                    payload.getMsgId(), e.getMessage(), e);
        }
    }

    // ==================== 私有方法 ====================

    /**
     * 根据重试次数获取下一次重试延迟
     */
    private long getRetryDelay(int retryCount) {
        if (retryCount < 0) retryCount = 0;
        if (retryCount >= RETRY_DELAYS.length) {
            return RETRY_DELAYS[RETRY_DELAYS.length - 1];
        }
        return RETRY_DELAYS[retryCount];
    }

    /**
     * 构建重试队列成员Key
     */
    private String buildRetryKey(String msgId) {
        return "retry:" + msgId;
    }

    /**
     * 构建消息内容Key
     */
    private String buildContentKey(String msgId) {
        return MSG_CONTENT_KEY + msgId;
    }

    /**
     * 从重试Key中提取消息ID
     */
    private String extractMsgId(String retryKey) {
        if (retryKey != null && retryKey.startsWith("retry:")) {
            return retryKey.substring(6);
        }
        return retryKey;
    }

    // ==================== 内部类 ====================

    /**
     * 消息重试负载
     */
    @lombok.Data
    @lombok.AllArgsConstructor
    @lombok.NoArgsConstructor
    public static class MessageRetryPayload implements java.io.Serializable {
        private static final long serialVersionUID = 1L;

        private String msgId;
        private String content;
        private String toUserId;
        private int retryCount;
        private long firstRetryTime;
    }

    /**
     * 重试统计信息
     */
    public record RetryStatistics(
            long totalRetry,
            long success,
            long failed,
            long dlq,
            long retryQueueSize,
            long dlqQueueSize
    ) {}

    // ==================== RetryHandler接口 ====================

    /**
     * 消息重试处理器接口
     */
    public interface ImMessageRetryHandler {
        /**
         * 处理消息重试
         *
         * @param payload 消息负载
         * @return 是否重试成功
         */
        boolean handleRetry(MessageRetryPayload payload);
    }
}
