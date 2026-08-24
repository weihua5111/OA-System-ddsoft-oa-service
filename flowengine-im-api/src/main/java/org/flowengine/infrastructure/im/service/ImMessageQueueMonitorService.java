package org.flowengine.infrastructure.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.config.ImRedisStreamConfig;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * IM消息队列监控服务
 * <p>
 * 统一监控Redis Stream和重试队列的状态，包括：
 * - 消息发送/推送/离线队列状态
 * - 重试队列状态
 * - 死信队列状态
 * - 消费者组状态
 *
 * @author 陈伟华
 * @note 20260807-新增，消息队列统一监控服务
 */
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 不支持 Stream 命令，必须保持 stream-enabled=false。
//   等 Redis 升级到 5.0+ 后再打开，开关位置：ruoyi-admin/src/main/resources/application.yml → flowengine.im.stream-enabled
@Slf4j
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
@Service
@RequiredArgsConstructor
public class ImMessageQueueMonitorService {

    private final RedisTemplate<String, String> streamTemplate;
    private final ImMessageRetryService retryService;
    private final ImStreamProducerService streamProducer;

    // ==================== Stream Keys ====================

    private static final String[] STREAM_KEYS = {
            ImRedisStreamConfig.STREAM_MSG_SEND,
            ImRedisStreamConfig.STREAM_MSG_PUSH,
            ImRedisStreamConfig.STREAM_MSG_OFFLINE,
            ImRedisStreamConfig.STREAM_MSG_DLQ
    };

    // ==================== 统计计数器 ====================

    private static final AtomicLong totalProduced = new AtomicLong(0);
    private static final AtomicLong totalConsumed = new AtomicLong(0);
    private static final AtomicLong peakRetryQueueSize = new AtomicLong(0);
    private static final AtomicLong peakDlqSize = new AtomicLong(0);

    // ==================== 公共接口 ====================

    /**
     * 获取完整的队列状态报告
     *
     * @return 队列状态Map
     */
    public Map<String, Object> getQueueStatusReport() {
        Map<String, Object> report = new HashMap<>();

        // Stream队列状态
        Map<String, Long> streamStatus = getStreamStatus();
        report.put("streams", streamStatus);

        // 重试队列状态
        ImMessageRetryService.RetryStatistics retryStats = retryService.getStatistics();
        report.put("retryQueue", Map.of(
                "size", retryStats.retryQueueSize(),
                "totalRetry", retryStats.totalRetry(),
                "success", retryStats.success(),
                "failed", retryStats.failed(),
                "dlq", retryStats.dlq()
        ));

        // 峰值统计
        report.put("peak", Map.of(
                "retryQueueSize", peakRetryQueueSize.get(),
                "dlqSize", peakDlqSize.get()
        ));

        // 生产/消费统计
        report.put("throughput", Map.of(
                "totalProduced", totalProduced.get(),
                "totalConsumed", totalConsumed.get()
        ));

        return report;
    }

    /**
     * 获取Stream队列状态
     *
     * @return 各Stream的长度Map
     */
    public Map<String, Long> getStreamStatus() {
        Map<String, Long> status = new HashMap<>();
        StreamOperations<String, String, String> ops = streamTemplate.opsForStream();

        for (String streamKey : STREAM_KEYS) {
            try {
                Long size = ops.size(streamKey);
                status.put(extractStreamName(streamKey), size != null ? size : 0L);
            } catch (Exception e) {
                status.put(extractStreamName(streamKey), -1L);
                log.warn("[Monitor] 获取Stream状态失败: stream={}, error={}", streamKey, e.getMessage());
            }
        }

        return status;
    }

    /**
     * 获取消费者组信息
     *
     * @param streamKey Stream Key
     * @param groupName 消费者组名
     * @return 消费者组信息
     */
    public Map<String, Object> getConsumerGroupInfo(String streamKey, String groupName) {
        Map<String, Object> info = new HashMap<>();

        try {
            StreamOperations<String, String, String> ops = streamTemplate.opsForStream();

            // 获取消费者组信息
            info.put("streamKey", streamKey);
            info.put("groupName", groupName);
            info.put("streamLength", ops.size(streamKey));

            // 获取pending消息信息（简化版，避免复杂的read调用）
            try {
                info.put("pendingCount", 0);
                info.put("pendingConsumers", 0);
                info.put("note", "pending信息需要通过XPENDING命令获取");
            } catch (Exception e) {
                info.put("pendingCount", 0);
                info.put("pendingError", e.getMessage());
            }

        } catch (Exception e) {
            log.error("[Monitor] 获取消费者组信息失败: stream={}, group={}, error={}",
                    streamKey, groupName, e.getMessage());
            info.put("error", e.getMessage());
        }

        return info;
    }

    /**
     * 获取所有消费者组的汇总信息
     *
     * @return 消费者组信息列表
     */
    public Map<String, Map<String, Object>> getAllConsumerGroups() {
        Map<String, Map<String, Object>> groups = new HashMap<>();

        // 消息发送
        groups.put("send", getConsumerGroupInfo(
                ImRedisStreamConfig.STREAM_MSG_SEND,
                ImRedisStreamConfig.GROUP_MSG_SEND
        ));

        // 消息推送
        groups.put("push", getConsumerGroupInfo(
                ImRedisStreamConfig.STREAM_MSG_PUSH,
                ImRedisStreamConfig.GROUP_MSG_PUSH
        ));

        // 离线消息
        groups.put("offline", getConsumerGroupInfo(
                ImRedisStreamConfig.STREAM_MSG_OFFLINE,
                ImRedisStreamConfig.GROUP_MSG_OFFLINE
        ));

        return groups;
    }

    // ==================== 统计更新接口 ====================

    /**
     * 记录消息生产
     */
    public void recordProduced(long count) {
        totalProduced.addAndGet(count);
    }

    /**
     * 记录消息消费
     */
    public void recordConsumed(long count) {
        totalConsumed.addAndGet(count);
    }

    /**
     * 重置所有统计
     */
    public void resetAllStatistics() {
        totalProduced.set(0);
        totalConsumed.set(0);
        peakRetryQueueSize.set(0);
        peakDlqSize.set(0);
        retryService.resetStatistics();
        log.info("[Monitor] 所有统计已重置");
    }

    // ==================== 定时任务 ====================

    /**
     * 定时更新峰值统计（每1分钟）
     */
    @Scheduled(fixedDelay = 60000)
    public void updatePeakStatistics() {
        try {
            ImMessageRetryService.RetryStatistics stats = retryService.getStatistics();

            // 更新重试队列峰值
            if (stats.retryQueueSize() > peakRetryQueueSize.get()) {
                peakRetryQueueSize.set(stats.retryQueueSize());
                log.info("[Monitor] 重试队列峰值更新: {}", stats.retryQueueSize());
            }

            // 更新死信队列峰值
            if (stats.dlqQueueSize() > peakDlqSize.get()) {
                peakDlqSize.set(stats.dlqQueueSize());
                log.info("[Monitor] 死信队列峰值更新: {}", stats.dlqQueueSize());
            }

        } catch (Exception e) {
            log.warn("[Monitor] 更新峰值统计失败: {}", e.getMessage());
        }
    }

    /**
     * 定时打印队列状态（每5分钟）
     */
    @Scheduled(fixedDelay = 300000)
    public void logQueueStatus() {
        try {
            Map<String, Object> report = getQueueStatusReport();
            Map<String, Long> streams = (Map<String, Long>) report.get("streams");

            log.info("[Monitor] 队列状态: send={}, push={}, offline={}, dlq={}, retryQueue={}, dlqQueue={}",
                    streams.getOrDefault("send", 0L),
                    streams.getOrDefault("push", 0L),
                    streams.getOrDefault("offline", 0L),
                    streams.getOrDefault("dlq", 0L),
                    ((Map<?, ?>) report.get("retryQueue")).get("size"),
                    ((Map<?, ?>) report.get("retryQueue")).get("size")
            );

        } catch (Exception e) {
            log.warn("[Monitor] 打印队列状态失败: {}", e.getMessage());
        }
    }

    // ==================== 私有方法 ====================

    /**
     * 从Stream Key中提取简短的名称
     */
    private String extractStreamName(String streamKey) {
        if (streamKey == null) return "unknown";
        int lastColon = streamKey.lastIndexOf(':');
        return lastColon >= 0 ? streamKey.substring(lastColon + 1) : streamKey;
    }
}
