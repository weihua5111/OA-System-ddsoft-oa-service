package org.flowengine.community.config;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.service.CommunityDistributedLockPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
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
 *
 * <p>20261208-chenweihua：原释放逻辑是 GET 比对 value 后再 DEL，两步之间存在竞态——
 * 锁过期被他人重新占有时，本线程会误删后来者的锁。改为 Lua 脚本原子比对并删除；
 * 同时为持锁期间启动续期，避免长任务在租约到期后失去互斥保护。</p>
 */
@Component
@RequiredArgsConstructor
public class CommunityDistributedLockService implements CommunityDistributedLockPort {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityDistributedLockService.class);

    private final StringRedisTemplate communityStringRedisTemplate;

    private static final String LOCK_PREFIX = CommunityRedisConfig.CACHE_LOCK;
    private static final long LOCK_WAIT_TIME = 3L;
    private static final long LOCK_LEASE_TIME = 30L;
    /** 续期间隔取租约的 1/3：即使一次续期失败，仍有 2/3 租约窗口可重试 */
    private static final long RENEW_INTERVAL_SECONDS = LOCK_LEASE_TIME / 3;

    /**
     * 仅当 value 匹配时才删除，避免误删已过期后被他人重新占有的锁。
     */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT;
    /**
     * 仅当 value 匹配时才续期，避免为已被他人占有的锁延长租约。
     */
    private static final DefaultRedisScript<Long> RENEW_SCRIPT;

    static {
        UNLOCK_SCRIPT = new DefaultRedisScript<>(
                "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
                Long.class);
        RENEW_SCRIPT = new DefaultRedisScript<>(
                "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('pexpire', KEYS[1], ARGV[2]) else return 0 end",
                Long.class);
    }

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
                    ScheduledExecutorService renewer = startRenewer(fullKey, uuid);
                    try {
                        return supplier.get();
                    } finally {
                        stopRenewer(renewer);
                    }
                }

                Thread.sleep(50);
            }

            log.warn("[Community] 获取分布式锁超时: {}", fullKey);
            throw new ServiceException("系统繁忙，请稍后重试");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceException("操作被中断");
        } finally {
            releaseLock(fullKey, uuid);
        }
    }

    /**
     * 启动单线程续期器；仅在成功持锁后调用。
     * 守护线程不阻塞 JVM 退出，异常只记日志、不打断业务线程。
     */
    private ScheduledExecutorService startRenewer(String fullKey, String uuid) {
        ScheduledExecutorService renewer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "community-lock-renew-" + fullKey);
            t.setDaemon(true);
            return t;
        });
        renewer.scheduleAtFixedRate(() -> {
            try {
                Long result = communityStringRedisTemplate.execute(
                        RENEW_SCRIPT,
                        Collections.singletonList(fullKey),
                        uuid,
                        String.valueOf(LOCK_LEASE_TIME * 1000));
                if (result == null || result == 0L) {
                    log.warn("[Community] 续期失败，锁可能已过期或被他人占有: {}", fullKey);
                }
            } catch (Exception e) {
                log.warn("[Community] 续期异常: key={}, error={}", fullKey, e.getMessage());
            }
        }, RENEW_INTERVAL_SECONDS, RENEW_INTERVAL_SECONDS, TimeUnit.SECONDS);
        return renewer;
    }

    private void stopRenewer(ScheduledExecutorService renewer) {
        try {
            renewer.shutdownNow();
        } catch (Exception e) {
            log.warn("[Community] 停止续期器异常: {}", e.getMessage());
        }
    }

    /**
     * Lua 原子释放；比对不匹配时不删除，避免误删他人锁。
     */
    private void releaseLock(String fullKey, String uuid) {
        try {
            Long result = communityStringRedisTemplate.execute(
                    UNLOCK_SCRIPT, Collections.singletonList(fullKey), uuid);
            if (result != null && result > 0) {
                log.debug("[Community] 释放分布式锁: {}", fullKey);
            } else {
                log.warn("[Community] 未释放锁（未持有或已过期）: {}", fullKey);
            }
        } catch (Exception e) {
            log.warn("[Community] 释放锁异常: key={}, error={}", fullKey, e.getMessage());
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
}
