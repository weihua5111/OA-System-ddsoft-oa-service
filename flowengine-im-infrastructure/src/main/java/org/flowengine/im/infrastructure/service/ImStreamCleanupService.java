package org.flowengine.im.infrastructure.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;

/**
 * IM Redis Stream 清理服务
 * <p>
 * 专门负责 Redis Stream 的清理、监控等维护工作
 * </p>
 *
 * @author flowengine
 * @date 2026-08-07
 */
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 不支持 Stream 命令，必须保持 stream-enabled=false。
//   等 Redis 升级到 5.0+ 后再打开，开关位置：ruoyi-admin/src/main/resources/application.yml → flowengine.im.stream-enabled
@Slf4j
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
@Service
public class ImStreamCleanupService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String STREAM_KEY = "im:stream:messages";
    private static final String PENDING_MESSAGES_KEY = "im:stream:pending";
    private static final String GROUP_KEY_PREFIX = "im:stream:group:";

    public ImStreamCleanupService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 清理过期消息（建议定时任务调用）
     */
    public long trimMessages(long maxLength) {
        try {
            Long trimmed = redisTemplate.opsForStream().trim(STREAM_KEY, maxLength, true);
            log.info("[IM-Cleanup] 清理过期消息: maxLength={}, trimmed={}", maxLength, trimmed);
            return trimmed != null ? trimmed : 0;
        } catch (Exception e) {
            log.error("[IM-Cleanup] 清理过期消息异常", e);
            return 0;
        }
    }

    /**
     * 获取 Stream 信息
     */
    public StreamInfo.XInfoStream getStreamInfo() {
        try {
            return redisTemplate.opsForStream().info(STREAM_KEY);
        } catch (Exception e) {
            log.error("[IM-Cleanup] 获取Stream信息异常", e);
            return null;
        }
    }

    /**
     * 获取 Stream 长度
     */
    public long getStreamLength() {
        try {
            Long length = redisTemplate.opsForStream().size(STREAM_KEY);
            return length != null ? length : 0;
        } catch (Exception e) {
            log.error("[IM-Cleanup] 获取Stream长度异常", e);
            return 0;
        }
    }

    /**
     * 获取待处理消息统计
     */
    public Map<String, Object> getPendingStats() {
        Map<String, Object> stats = new HashMap<>();
        try {
            Long streamLength = redisTemplate.opsForStream().size(STREAM_KEY);
            stats.put("streamLength", streamLength != null ? streamLength : 0);

            StreamInfo.XInfoStream info = getStreamInfo();
            if (info != null) {
                try {
                    stats.put("firstEntry", info.getFirstEntry());
                    stats.put("lastEntry", info.getLastEntry());
                } catch (Exception e) {
                    // 忽略
                }
            }

            Long pendingCount = redisTemplate.opsForZSet().zCard(PENDING_MESSAGES_KEY);
            stats.put("pendingCount", pendingCount != null ? pendingCount : 0);

            Long groupCount = redisTemplate.opsForSet().size(GROUP_KEY_PREFIX.replace(":", ""));
            stats.put("groupCount", groupCount != null ? groupCount : 0);
        } catch (Exception e) {
            log.error("[IM-Cleanup] 获取待处理统计异常", e);
        }
        return stats;
    }
}
