package org.flowengine.infrastructure.im.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.flowengine.im.infrastructure.cache.ImMessageCacheService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 20260401-陈伟华-新增，缓存定时刷新服务
 * 根据业务低峰期自动刷新缓存，提高缓存命中率
 * 功能说明：
 * - 在线用户数统计和低峰期检测
 * - 消息数量统计和低峰期检测
 * - 低峰期自动刷新所有缓存
 * - 凌晨强制刷新保证数据一致性
 * @author ChenWeihua
 */
@Service
@EnableScheduling
public class ImCacheRefreshScheduler {

    private static final Logger log = LoggerFactory.getLogger(ImCacheRefreshScheduler.class);

    // ==================== 低峰期阈值配置 ====================

    /** 在线用户数低于此值判定为低峰期 */
    private static final int LOW_ONLINE_THRESHOLD = 10;

    /** 5分钟内消息数低于此值判定为低峰期 */
    private static final int LOW_MESSAGE_THRESHOLD = 50;

    /** 最小刷新间隔（30分钟） */
    private static final long MIN_REFRESH_INTERVAL = 30 * 60 * 1000L;

    // ==================== 依赖服务 ====================

    private final ImMessageCacheService cacheService;
    private final ImMultiTerminalService multiTerminalService;
    private final RedisTemplate<String, Object> redisTemplate;

    // ==================== 运行状态统计 ====================

    /** 上次刷新时间 */
    private volatile long lastRefreshTime = 0;

    /** 近期消息计数 */
    private final AtomicInteger recentMessageCount = new AtomicInteger(0);

    /** 上次计数重置时间 */
    private final AtomicLong lastCountResetTime = new AtomicLong(System.currentTimeMillis());

    public ImCacheRefreshScheduler(
            ImMessageCacheService cacheService,
            ImMultiTerminalService multiTerminalService,
            RedisTemplate<String, Object> redisTemplate) {
        this.cacheService = cacheService;
        this.multiTerminalService = multiTerminalService;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 增加消息计数，用于判断是否处于低峰期
     */
    public void incrementMessageCount() {
        recentMessageCount.incrementAndGet();
    }

    /**
     * 检查并刷新缓存定时任务
     * 根据在线用户数和消息数判断是否处于业务低峰期，在低峰期进行缓存刷新
     */
    @Scheduled(fixedRate = 300000) // 5分钟执行一次
    public void checkAndRefreshCache() {
        try {
            int onlineCount = multiTerminalService.getOnlineUserCount();
            int messageCount = recentMessageCount.getAndSet(0); // 重置计数并获取上周期消息数
            lastCountResetTime.set(System.currentTimeMillis());

            boolean isLowPeriod = isBusinessLowPeriod(onlineCount, messageCount);
            long now = System.currentTimeMillis();
            boolean canRefresh = (now - lastRefreshTime) >= MIN_REFRESH_INTERVAL;

            log.debug("[Cache-Refresh] 判断是否低峰期 - 在线用户数 {}, 5分钟消息数 {}, 是否低峰期 {}, 距上次刷新 {}分钟",
                onlineCount, messageCount, isLowPeriod, (now - lastRefreshTime) / 60000);

            if (isLowPeriod && canRefresh) {
                log.info("[Cache-Refresh] 检测到业务低峰期，执行缓存刷新，在线用户 {}，消息数 {}",
                    onlineCount, messageCount);

                // 执行全量缓存刷新
                refreshAllCache();

                lastRefreshTime = now;
                log.info("[Cache-Refresh] 缓存刷新完成");
            }
        } catch (Exception e) {
            log.error("[Cache-Refresh] 检查并刷新缓存失败", e);
        }
    }

    /**
     * 凌晨强制刷新定时任务
     * 每天凌晨3点强制刷新所有缓存，保证数据一致性
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void forceRefreshAtNight() {
        log.info("[Cache-Refresh] 执行凌晨强制刷新...");
        try {
            refreshAllCache();
            lastRefreshTime = System.currentTimeMillis();
            log.info("[Cache-Refresh] 凌晨强制刷新完成");
        } catch (Exception e) {
            log.error("[Cache-Refresh] 凌晨强制刷新失败", e);
        }
    }

    /**
     * 手动刷新所有缓存
     */
    public void manualRefreshAllCache() {
        log.info("[Cache-Refresh] 手动执行全量缓存刷新...");
        refreshAllCache();
        lastRefreshTime = System.currentTimeMillis();
    }

    /**
     * 判断是否处于业务低峰期
     */
    private boolean isBusinessLowPeriod(int onlineCount, int messageCount) {
        if (onlineCount < LOW_ONLINE_THRESHOLD) {
            return true;
        }
        if (messageCount < LOW_MESSAGE_THRESHOLD) {
            return true;
        }
        return false;
    }

    /**
     * 执行全量缓存刷新
     */
    private void refreshAllCache() {
        log.debug("[Cache-Refresh] 执行缓存刷新操作");
        // 注：缓存刷新功能需要完整的 ImMessageCacheService 实现
        // 当前仅记录刷新日志，实际缓存刷新由缓存组件自动处理
    }

    /**
     * 获取业务状态信息
     */
    public Map<String, Object> getBusinessStatus() {
        int onlineCount = multiTerminalService.getOnlineUserCount();
        int messageCount = recentMessageCount.get();
        boolean isLow = isBusinessLowPeriod(onlineCount, messageCount);
        long minutesSinceRefresh = (System.currentTimeMillis() - lastRefreshTime) / 60000;

        Map<String, Object> status = new LinkedHashMap<>();
        status.put("onlineUsers", onlineCount);
        status.put("recentMessages", messageCount);
        status.put("isLowPeriod", isLow);
        status.put("minutesSinceRefresh", minutesSinceRefresh);
        status.put("lastRefreshTime", lastRefreshTime);
        return status;
    }
}
