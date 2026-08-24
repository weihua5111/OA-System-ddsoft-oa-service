package org.flowengine.im.infrastructure.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * IM Stream 消息队列定时清理任务
 * <p>
 * 负责定期清理过期消息、处理重试队列
 * </p>
 *
 * @author flowengine
 * @date 2026-08-07
 */
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 不支持 XTRIM/XLEN 等 Stream 命令，必须保持 stream-enabled=false。
//   等 Redis 升级到 5.0+ 后再打开，开关位置：ruoyi-admin/src/main/resources/application.yml → flowengine.im.stream-enabled
@Slf4j
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
@Component
@RequiredArgsConstructor
public class ImStreamCleanupScheduler {

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * Stream 最大保留消息数
     */
    private static final long MAX_STREAM_LENGTH = 1000000L;

    /**
     * Stream Key
     */
    private static final String STREAM_KEY = "im:stream:messages";

    /**
     * 重试消息 Key 前缀
     */
    private static final String RETRY_KEY_PREFIX = "im:msg:retry:";

    /**
     * 待处理消息队列 Key
     */
    private static final String PENDING_MESSAGES_KEY = "im:stream:pending";

    /**
     * 最大重试次数
     */
    private static final int MAX_RETRY_COUNT = 3;

    /**
     * 每小时执行一次：清理过期消息
     */
    @Scheduled(fixedRate = 3600000) // 1小时
    public void cleanupExpiredMessages() {
        try {
            log.info("[IM-Stream-Scheduler] 开始清理过期消息...");

            long trimmed = trimMessages(MAX_STREAM_LENGTH);

            log.info("[IM-Stream-Scheduler] 清理完成: trimmed={}", trimmed);
        } catch (Exception e) {
            log.error("[IM-Stream-Scheduler] 清理过期消息异常", e);
        }
    }

    /**
     * 每5分钟执行一次：处理超时未确认的消息
     */
    @Scheduled(fixedRate = 300000) // 5分钟
    public void handleTimeoutMessages() {
        try {
            log.debug("[IM-Stream-Scheduler] 开始处理超时消息...");

            // 获取所有待处理消息
            Set<Object> pendingEntries = redisTemplate.opsForZSet()
                    .range(PENDING_MESSAGES_KEY, 0, -1);

            if (pendingEntries == null || pendingEntries.isEmpty()) {
                return;
            }

            int retryCount = 0;

            for (Object entry : pendingEntries) {
                String entryStr = String.valueOf(entry);
                // 格式: userId:msgId
                String[] parts = entryStr.split(":", 2);
                if (parts.length < 2) {
                    continue;
                }

                String userId = parts[0];
                String msgId = parts[1];

                // 检查是否超过重试次数
                if (isMaxRetryExceeded(userId, msgId)) {
                    // 超过最大重试次数，从待处理队列移除
                    redisTemplate.opsForZSet().remove(PENDING_MESSAGES_KEY, entry);
                    log.warn("[IM-Stream-Scheduler] 消息重试次数超限已移除: userId={}, msgId={}", userId, msgId);
                }
            }

            if (retryCount > 0) {
                log.info("[IM-Stream-Scheduler] 处理超时消息完成: retryCount={}", retryCount);
            }

        } catch (Exception e) {
            log.error("[IM-Stream-Scheduler] 处理超时消息异常", e);
        }
    }

    /**
     * 每10分钟执行一次：上报队列统计
     */
    @Scheduled(fixedRate = 600000) // 10分钟
    public void reportQueueStats() {
        try {
            Map<String, Object> stats = getPendingStats();

            log.info("[IM-Stream-Scheduler] 队列统计: streamLength={}, pendingCount={}, groupCount={}",
                    stats.get("streamLength"),
                    stats.get("pendingCount"),
                    stats.get("groupCount"));
        } catch (Exception e) {
            log.error("[IM-Stream-Scheduler] 上报队列统计异常", e);
        }
    }

    // ==================== 私有方法 ====================

    private long trimMessages(long maxLength) {
        try {
            Long trimmed = redisTemplate.opsForStream().trim(STREAM_KEY, maxLength, true);
            return trimmed != null ? trimmed : 0;
        } catch (Exception e) {
            log.error("[IM-Stream-Scheduler] trimMessages异常", e);
            return 0;
        }
    }

    private boolean isMaxRetryExceeded(String userId, String msgId) {
        String retryKey = RETRY_KEY_PREFIX + userId;
        Object count = redisTemplate.opsForHash().get(retryKey, msgId);
        if (count != null) {
            return Integer.parseInt(count.toString()) >= MAX_RETRY_COUNT;
        }
        return false;
    }

    private Map<String, Object> getPendingStats() {
        Map<String, Object> stats = new java.util.HashMap<>();
        try {
            Long streamLength = redisTemplate.opsForStream().size(STREAM_KEY);
            stats.put("streamLength", streamLength != null ? streamLength : 0);

            Long pendingCount = redisTemplate.opsForZSet().zCard(PENDING_MESSAGES_KEY);
            stats.put("pendingCount", pendingCount != null ? pendingCount : 0);

            Long groupCount = redisTemplate.opsForSet().size("im:stream:group");
            stats.put("groupCount", groupCount != null ? groupCount : 0);
        } catch (Exception e) {
            log.error("[IM-Stream-Scheduler] getPendingStats异常", e);
        }
        return stats;
    }
}
