package org.flowengine.community.config;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 社区模块分布式锁服务
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 分布式场景必须使用分布式锁控制
 * - 分布式锁需做好超时释放、重入控制
 * - key命名规范：community:lock:业务域:主键
 * </p>
 */
@Component
@RequiredArgsConstructor
public class CommunityDistributedLockService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityDistributedLockService.class);

    private final StringRedisTemplate communityStringRedisTemplate;

    private static final String LOCK_PREFIX = CommunityRedisConfig.CACHE_LOCK;
    private static final long LOCK_WAIT_TIME = 3L;
    private static final long LOCK_LEASE_TIME = 30L;

    /**
     * 执行带分布式锁的业务逻辑
     */
    public <T> T executeWithLock(String lockKey, Supplier<T> supplier) {
        String fullKey = LOCK_PREFIX + lockKey;
        String uuid = UUID.randomUUID().toString();
        long startTime = System.currentTimeMillis();

        try {
            while (System.currentTimeMillis() - startTime < LOCK_WAIT_TIME * 1000) {
                Boolean acquired = communityStringRedisTemplate.opsForValue()
                        .setIfAbsent(fullKey, uuid, Duration.ofSeconds(LOCK_LEASE_TIME));

                if (Boolean.TRUE.equals(acquired)) {
                    log.debug("[Community] 获取分布式锁成功: {}", fullKey);
                    return supplier.get();
                }

                Thread.sleep(50);
            }

            log.warn("[Community] 获取分布式锁超时: {}", fullKey);
            throw new ServiceException("系统繁忙，请稍后重试");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceException("操作被中断");
        } finally {
            String currentValue = communityStringRedisTemplate.opsForValue().get(fullKey);
            if (uuid.equals(currentValue)) {
                communityStringRedisTemplate.delete(fullKey);
                log.debug("[Community] 释放分布式锁: {}", fullKey);
            }
        }
    }

    /**
     * 执行带分布式锁的无返回值操作
     */
    public void executeWithLock(String lockKey, Runnable runnable) {
        executeWithLock(lockKey, () -> {
            runnable.run();
            return null;
        });
    }

    /**
     * 文章创建分布式锁Key
     */
    public static String articleCreateLockKey(String title) {
        return "article:create:" + title.hashCode();
    }

    /**
     * 文章更新分布式锁Key
     */
    public static String articleUpdateLockKey(Long id) {
        return "article:update:" + id;
    }

    /**
     * 评论提交防重分布式锁Key
     */
    public static String commentPublishLockKey(Long articleId, String userId) {
        return "comment:publish:" + articleId + ":" + userId;
    }

    /**
     * 问答创建分布式锁Key
     */
    public static String questionCreateLockKey(String title) {
        return "question:create:" + title.hashCode();
    }

    /**
     * 投票提交分布式锁Key
     */
    public static String voteSubmitLockKey(Long voteId, String userId) {
        return "vote:submit:" + voteId + ":" + userId;
    }

    /**
     * 活动报名分布式锁Key
     */
    public static String activityRegisterLockKey(Long activityId, String userId) {
        return "activity:register:" + activityId + ":" + userId;
    }

    /**
     * 活动签到分布式锁Key
     */
    public static String activitySigninLockKey(Long activityId, String userId) {
        return "activity:signin:" + activityId + ":" + userId;
    }
}
