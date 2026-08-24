package org.flowengine.im.infrastructure.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * FlowEngine IM 智能缓存预热调度器
 *
 * <p>性能优化：根据实际业务指标（在线人数、消息并发）判断业务低谷，自动刷新缓存
 *
 * <p>低谷判断条件：
 * <ul>
 *   <li>在线人数 &lt; LOW_ONLINE_THRESHOLD（默认10人）</li>
 *   <li>或 最近5分钟消息数 &lt; LOW_MESSAGE_THRESHOLD（默认50条）</li>
 * </ul>
 *
 * <p>兜底策略：每天凌晨3点强制刷新，保证数据一致性
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
public class ImCachePreheatScheduler {

    private final RedisTemplate<String, Object> redisTemplate;

    // ==================== 低谷判断阈值（可根据业务调整） ====================

    /** 在线人数低谷阈值：低于此值认为是低谷期 */
    private static final int LOW_ONLINE_THRESHOLD = 10;

    /** 消息数低谷阈值：5分钟内消息数低于此值认为是低谷期 */
    private static final int LOW_MESSAGE_THRESHOLD = 50;

    /** 最小刷新间隔：30分钟（毫秒） */
    private static final long MIN_REFRESH_INTERVAL_MS = 30 * 60 * 1000L;

    /** Redis 消息计数器 key */
    private static final String MSG_COUNTER_KEY = "im:metrics:message:count:5min";

    /** Redis 上次刷新时间 key */
    private static final String LAST_REFRESH_KEY = "im:metrics:cache:last_refresh_time";

    /** Redis 在线人数 key（由 WebSocket Handler 维护） */
    private static final String ONLINE_COUNT_KEY = "im:metrics:online:count";

    // ==================== 消息计数器（用于统计并发） ====================

    /** 最近5分钟消息计数（内存缓存） */
    private final AtomicInteger recentMessageCount = new AtomicInteger(0);

    /** 上次重置计数时间（内存缓存） */
    private volatile long lastCountResetTime = System.currentTimeMillis();

    // ==================== 消息发送时调用，用于统计消息并发量 ====================

    /**
     * 消息发送时调用此方法，增加计数器
     * 建议在消息发送成功/入库后调用
     */
    public void incrementMessageCount() {
        recentMessageCount.incrementAndGet();
        // 同时写入 Redis（用于分布式场景）
        redisTemplate.opsForValue().increment(MSG_COUNTER_KEY);
        redisTemplate.expire(MSG_COUNTER_KEY, Duration.ofMinutes(6));
    }

    // ==================== 每5分钟检测一次是否处于业务低谷 ====================

    /**
     * 定时任务：每5分钟检测业务低谷并自动刷新缓存
     */
    @Scheduled(fixedRate = 300000) // 5分钟
    public void checkAndRefreshCache() {
        try {
            // 获取在线人数
            int onlineCount = getOnlineCount();
            // 获取并重置5分钟消息计数
            int messageCount = getAndResetMessageCount();

            // 判断是否处于低谷期
            boolean isLowPeriod = isBusinessLowPeriod(onlineCount, messageCount);
            // 判断是否满足刷新间隔
            boolean canRefresh = canRefreshNow();

            log.debug("[Preheat] 低谷检测 - 在线人数: {}, 5分钟消息数: {}, 是否低谷: {}, 距上次刷新: {}分钟",
                    onlineCount, messageCount, isLowPeriod, getMinutesSinceLastRefresh());

            if (isLowPeriod && canRefresh) {
                log.info("[Preheat] 检测到业务低谷（在线: {}, 消息: {}），开始刷新缓存...", onlineCount, messageCount);
                refreshAllCaches();
                recordRefreshTime();
                log.info("[Preheat] 智能刷新完成，下次访问时将加载最新数据");
            }
        } catch (Exception e) {
            log.error("[Preheat] 缓存预热检测失败", e);
        }
    }

    // ==================== 每天凌晨3点强制刷新（兜底策略） ====================

    /**
     * 定时任务：每天凌晨3点强制刷新（无论是否低谷，保证数据一致性）
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void forceRefreshAtNight() {
        try {
            log.info("[Preheat] 凌晨3点强制刷新缓存...");
            refreshAllCaches();
            recordRefreshTime();
            log.info("[Preheat] 凌晨缓存刷新完成");
        } catch (Exception e) {
            log.error("[Preheat] 凌晨强制刷新失败", e);
        }
    }

    // ==================== 手动触发缓存刷新（供管理接口调用） ====================

    /**
     * 手动触发全量缓存刷新
     * 供管理接口或运维调用
     */
    public void manualRefreshAllCache() {
        log.info("[Preheat] 手动刷新开始...");
        refreshAllCaches();
        recordRefreshTime();
        log.info("[Preheat] 手动刷新完成");
    }

    // ==================== 获取当前业务状态（供监控接口使用） ====================

    /**
     * 获取当前业务状态
     * 供 /fe/im/monitor 或运维监控使用
     */
    public Map<String, Object> getBusinessStatus() {
        int onlineCount = getOnlineCount();
        int messageCount = recentMessageCount.get();
        boolean isLow = isBusinessLowPeriod(onlineCount, messageCount);
        long minutesSinceRefresh = getMinutesSinceLastRefresh();
        boolean canRefresh = canRefreshNow();

        return Map.of(
                "onlineCount", onlineCount,
                "messageCount5Min", messageCount,
                "isBusinessLowPeriod", isLow,
                "minutesSinceLastRefresh", minutesSinceRefresh,
                "canRefreshNow", canRefresh,
                "lowOnlineThreshold", LOW_ONLINE_THRESHOLD,
                "lowMessageThreshold", LOW_MESSAGE_THRESHOLD,
                "minRefreshIntervalMinutes", MIN_REFRESH_INTERVAL_MS / 60000
        );
    }

    // ==================== 私有工具方法 ====================

    /**
     * 获取当前在线人数
     */
    private int getOnlineCount() {
        try {
            Object count = redisTemplate.opsForValue().get(ONLINE_COUNT_KEY);
            if (count != null) {
                return Integer.parseInt(count.toString());
            }
        } catch (Exception e) {
            log.warn("[Preheat] 获取在线人数失败: {}", e.getMessage());
        }
        return 0;
    }

    /**
     * 获取并重置5分钟消息计数
     */
    private int getAndResetMessageCount() {
        try {
            // 先从 Redis 获取
            Object count = redisTemplate.opsForValue().get(MSG_COUNTER_KEY);
            int messageCount = 0;
            if (count != null) {
                messageCount = Integer.parseInt(count.toString());
            }
            // 重置 Redis 计数器
            redisTemplate.delete(MSG_COUNTER_KEY);
            // 更新内存计数器
            recentMessageCount.set(0);
            lastCountResetTime = System.currentTimeMillis();
            return messageCount;
        } catch (Exception e) {
            log.warn("[Preheat] 获取消息计数失败: {}", e.getMessage());
            return recentMessageCount.getAndSet(0);
        }
    }

    /**
     * 判断是否处于业务低谷期
     */
    private boolean isBusinessLowPeriod(int onlineCount, int messageCount) {
        // 条件1：在线人数很少
        if (onlineCount < LOW_ONLINE_THRESHOLD) {
            return true;
        }
        // 条件2：消息很少（说明用户虽然在线但不活跃）
        if (messageCount < LOW_MESSAGE_THRESHOLD) {
            return true;
        }
        return false;
    }

    /**
     * 判断是否可以刷新（距上次刷新是否超过最小间隔）
     */
    private boolean canRefreshNow() {
        return getMinutesSinceLastRefresh() >= (MIN_REFRESH_INTERVAL_MS / 60000);
    }

    /**
     * 获取距上次刷新的分钟数
     */
    private long getMinutesSinceLastRefresh() {
        try {
            Object lastTime = redisTemplate.opsForValue().get(LAST_REFRESH_KEY);
            if (lastTime != null) {
                long lastRefreshMs = Long.parseLong(lastTime.toString());
                return (System.currentTimeMillis() - lastRefreshMs) / 60000;
            }
        } catch (Exception e) {
            log.warn("[Preheat] 获取上次刷新时间失败: {}", e.getMessage());
        }
        return Long.MAX_VALUE; // 首次刷新，允许执行
    }

    /**
     * 记录本次刷新时间
     */
    private void recordRefreshTime() {
        redisTemplate.opsForValue().set(LAST_REFRESH_KEY, String.valueOf(System.currentTimeMillis()));
    }

    /**
     * 执行全量缓存刷新
     */
    private void refreshAllCaches() {
        try {
            // 1. 刷新会话列表缓存（清除所有用户的会话缓存）
            refreshSessionListCache();

            // 2. 刷新未读数缓存
            refreshUnreadCountCache();

            // 3. 刷新群组成员缓存
            refreshGroupMembersCache();

            // 4. 刷新消息缓存
            refreshMessageCache();

            log.info("[Preheat] 全量缓存刷新完成");
        } catch (Exception e) {
            log.error("[Preheat] 缓存刷新失败", e);
            throw e;
        }
    }

    /**
     * 刷新会话列表缓存
     */
    private void refreshSessionListCache() {
        try {
            // 扫描所有会话列表缓存 key 并删除
            Set<String> keys = redisTemplate.keys("im:session:list:*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.debug("[Preheat] 刷新会话列表缓存，删除 {} 个 key", keys.size());
            }
        } catch (Exception e) {
            log.warn("[Preheat] 刷新会话列表缓存失败: {}", e.getMessage());
        }
    }

    /**
     * 刷新未读数缓存
     */
    private void refreshUnreadCountCache() {
        try {
            // 扫描所有未读数缓存 key 并删除
            Set<String> keys = redisTemplate.keys("im:unread:*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.debug("[Preheat] 刷新未读数缓存，删除 {} 个 key", keys.size());
            }
        } catch (Exception e) {
            log.warn("[Preheat] 刷新未读数缓存失败: {}", e.getMessage());
        }
    }

    /**
     * 刷新群组成员缓存
     */
    private void refreshGroupMembersCache() {
        try {
            // 扫描所有群组成员缓存 key 并删除
            Set<String> keys = redisTemplate.keys("im:group:members:*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.debug("[Preheat] 刷新群组成员缓存，删除 {} 个 key", keys.size());
            }
        } catch (Exception e) {
            log.warn("[Preheat] 刷新群组成员缓存失败: {}", e.getMessage());
        }
    }

    /**
     * 刷新消息缓存
     */
    private void refreshMessageCache() {
        try {
            // 扫描所有消息缓存 key 并删除
            Set<String> keys = redisTemplate.keys("im:msg:*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.debug("[Preheat] 刷新消息缓存，删除 {} 个 key", keys.size());
            }
        } catch (Exception e) {
            log.warn("[Preheat] 刷新消息缓存失败: {}", e.getMessage());
        }
    }
}
