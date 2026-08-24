package org.flowengine.market.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Market模块分布式锁服务
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 所有写并发操作必须使用 Redisson 分布式锁
 * - 使用 tryLock + finally unlock 模式
 * - 锁等待时间 3s，锁持有时间 30s
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketLockService {

    private final RedissonClient redissonClient;

    /**
     * 获取分布式可重入锁
     */
    public RLock getLock(String lockKey) {
        return redissonClient.getLock(lockKey);
    }

    /**
     * 尝试获取分布式锁
     *
     * @param lockKey   锁key
     * @param waitTime  等待时间（秒）
     * @param leaseTime 持有时间（秒）
     * @return 是否获取成功
     */
    public boolean tryLock(String lockKey, long waitTime, long leaseTime) {
        try {
            return redissonClient.getLock(lockKey).tryLock(waitTime, leaseTime, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[Market] 获取锁被中断, lockKey={}", lockKey);
            return false;
        }
    }

    /**
     * 释放分布式锁
     */
    public void unlock(String lockKey) {
        try {
            redissonClient.getLock(lockKey).unlock();
            log.debug("[Market] 释放锁成功, lockKey={}", lockKey);
        } catch (Exception e) {
            log.warn("[Market] 释放锁失败, lockKey={}", lockKey, e);
        }
    }

    /**
     * 尝试获取锁，执行任务，释放锁
     *
     * @param lockKey  锁key
     * @param runnable 任务
     * @return 是否成功执行
     */
    public boolean tryExecute(String lockKey, Runnable runnable) {
        return tryExecute(lockKey, 3, 30, runnable);
    }

    /**
     * 尝试获取锁，执行任务，释放锁
     */
    public boolean tryExecute(String lockKey, long waitTime, long leaseTime, Runnable runnable) {
        if (!tryLock(lockKey, waitTime, leaseTime)) {
            log.warn("[Market] 获取锁失败, lockKey={}", lockKey);
            return false;
        }
        try {
            runnable.run();
            return true;
        } finally {
            unlock(lockKey);
        }
    }
}
