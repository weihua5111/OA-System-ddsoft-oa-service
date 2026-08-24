package org.flowengine.workflow.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 流程用户缓存服务
 *
 * 功能覆盖:
 * - 用户信息缓存（避免N+1查询）
 * - 批量查询缓存
 * - 缓存清理（清除用户缓存）
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Component
public class WorkflowUserCacheService {

    /** 用户信息缓存 - 5分钟过期，最大1000个用户 */
    private final Cache<String, Map<String, Object>> userCache;

    /** 批量查询缓存 - 1分钟过期，最大100个批次 */
    private final Cache<String, Map<String, Map<String, Object>>> batchQueryCache;

    public WorkflowUserCacheService() {
        // 用户信息缓存，5分钟过期，最大1000个用户
        this.userCache = Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();

        // 批量查询缓存，1分钟过期，最大100个批次
        this.batchQueryCache = Caffeine.newBuilder()
                .maximumSize(100)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();

        log.info("流程用户缓存服务初始化完成");
    }

    /**
     * 获取用户信息（带缓存）
     */
    public Map<String, Object> getUser(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            return null;
        }

        return userCache.get(userId, key -> {
            log.trace("缓存未命中，查询用户: {}", key);
            return null;
        });
    }

    /**
     * 放入用户缓存
     */
    public void putUser(String userId, Map<String, Object> userInfo) {
        if (userId != null && !userId.trim().isEmpty() && userInfo != null) {
            userCache.put(userId.trim(), userInfo);
            log.debug("用户信息已缓存: userId={}", userId);
        }
    }

    /**
     * 批量获取用户信息（解决N+1查询问题）
     */
    public Map<String, Map<String, Object>> getUsersBatch(java.util.Collection<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return new ConcurrentHashMap<>();
        }

        // 生成批次缓存key
        String batchKey = String.join(",", userIds.stream()
                .filter(id -> id != null && !id.trim().isEmpty())
                .sorted()
                .toList());

        return batchQueryCache.get(batchKey, key -> {
            log.debug("批量查询用户缓存: userCount={}", userIds.size());
            Map<String, Map<String, Object>> result = new ConcurrentHashMap<>();

            for (String userId : userIds) {
                if (userId != null && !userId.trim().isEmpty()) {
                    Map<String, Object> cachedUser = userCache.getIfPresent(userId);
                    if (cachedUser != null) {
                        result.put(userId, cachedUser);
                    }
                }
            }

            return result;
        });
    }

    /**
     * 预热用户缓存
     */
    public void warmUpUserCache(java.util.Collection<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }

        log.debug("预热用户缓存，用户数量: {}", userIds.size());
        getUsersBatch(userIds);
    }

    /**
     * 清理用户缓存
     *
     * @param loginName 登录名
     */
    public void clearUserCache(String loginName) {
        if (loginName == null || loginName.trim().isEmpty()) {
            return;
        }

        userCache.invalidate(loginName.trim());
        batchQueryCache.invalidateAll();
        log.info("清理用户缓存(登录名): loginName={}", loginName);
    }

    /**
     * 清理所有用户缓存
     */
    public void clearAllUserCache() {
        userCache.invalidateAll();
        batchQueryCache.invalidateAll();
        log.info("清理所有用户缓存");
    }

    /**
     * 获取缓存统计数据
     */
    public String getCacheStats() {
        com.github.benmanes.caffeine.cache.stats.CacheStats userStats = userCache.stats();
        com.github.benmanes.caffeine.cache.stats.CacheStats batchStats = batchQueryCache.stats();

        return "用户缓存统计 - 大小: " + userCache.estimatedSize() +
                ", 命中率: " + String.format("%.2f", userStats.hitRate() * 100) + "%" +
                ", 命中次数: " + userStats.hitCount() +
                ", 未命中次数: " + userStats.missCount() +
                " 批量查询缓存统计 - 大小: " + batchQueryCache.estimatedSize() +
                ", 命中率: " + String.format("%.2f", batchStats.hitRate() * 100) + "%" +
                ", 命中次数: " + batchStats.hitCount() +
                ", 未命中次数: " + batchStats.missCount();
    }

    /**
     * 检查用户是否在缓存中
     */
    public boolean isUserCached(String userId) {
        return userCache.getIfPresent(userId) != null;
    }

    /**
     * 获取缓存中的用户数量
     */
    public long getCachedUserCount() {
        return userCache.estimatedSize();
    }
}
