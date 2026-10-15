package org.flowengine.workflow.infrastructure.workflow.concurrent;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 工作流分布式锁
 *
 * <p>早期实现在方法体内 {@code new ReentrantLock()}，锁对象是每次调用独占的局部变量，
 * 既不能跨线程互斥更不能跨 JVM 互斥，是一颗"看起来能防并发、实际完全无效"的地雷。
 * 本实现改为 Redis 互斥量：{@code SET key token NX PX} 抢占 + Lua 脚本按 token 释放，
 * 保证多实例部署下同一业务键真正串行执行。
 *
 * <p>释放必须用 Lua 比对 token：若直接 DEL，在"本线程锁已过期、被其他线程抢占"的情况下
 * 会把别人刚拿到的锁删掉，互斥窗口再次被击穿。
 *
 * <p>key 命名规范：{@code workflow:lock:业务域:主键}
 */
@Slf4j
@Component
public class WorkflowDistributedLock {

    /** 锁键前缀，与其他业务模块的 Redis key 空间隔离 */
    private static final String LOCK_PREFIX = "workflow:lock:";

    /** 默认等待时长：与原实现 5 秒超时语义保持一致 */
    private static final long DEFAULT_WAIT_SECONDS = 5L;

    /** 默认租约时长：持有者宕机后自动过期，避免锁永久残留导致业务不可用 */
    private static final long DEFAULT_LEASE_SECONDS = 30L;

    /** 抢占失败后的重试间隔 */
    private static final long RETRY_INTERVAL_MILLIS = 50L;

    /** 释放锁脚本：只有持有者自己才能删自己的锁 */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 本线程已持有的锁（fullKey -> token）。
     * 原实现暴露的是可重入语义，嵌套调用同一把锁不应自我死锁；entry 在 exit 时立即移除，
     * 避免容器线程池复用带来的 ThreadLocal 残留。
     */
    private final ThreadLocal<Map<String, String>> heldLocks = ThreadLocal.withInitial(HashMap::new);

    public WorkflowDistributedLock(@Qualifier("workflowStringRedisTemplate") StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 执行带锁的操作（默认等待 5 秒、租约 30 秒）
     */
    public <T> T executeWithLock(String lockKey, Supplier<T> action) {
        return executeWithLock(lockKey, DEFAULT_WAIT_SECONDS, DEFAULT_LEASE_SECONDS, action);
    }

    /**
     * 执行带锁的操作（无返回值，默认等待 5 秒、租约 30 秒）
     */
    public void executeWithLock(String lockKey, Runnable action) {
        executeWithLock(lockKey, () -> {
            action.run();
            return null;
        });
    }

    /**
     * 执行带锁的操作，显式指定等待时长与租约时长
     *
     * @param lockKey   业务锁键（无需带前缀，内部统一加 {@code workflow:lock:}）
     * @param waitTime  最长等待秒数，超时抛业务异常而非无限阻塞
     * @param leaseTime 租约秒数，建议显著大于业务执行耗时上限
     * @param action    受保护的业务逻辑
     */
    public <T> T executeWithLock(String lockKey, long waitTime, long leaseTime, Supplier<T> action) {
        String fullKey = LOCK_PREFIX + lockKey;
        Map<String, String> held = heldLocks.get();

        // 同线程重入直接放行：e.g. 撤回 -> 内部再触发同一实例的另一处加锁逻辑
        if (held.containsKey(fullKey)) {
            return action.get();
        }

        String token = UUID.randomUUID().toString();
        try {
            if (!tryAcquire(fullKey, token, waitTime, leaseTime)) {
                log.warn("[Workflow] 获取分布式锁超时: {}", fullKey);
                throw new ServiceException("系统繁忙，请稍后重试");
            }
            held.put(fullKey, token);
            try {
                return action.get();
            } finally {
                held.remove(fullKey);
                if (held.isEmpty()) {
                    heldLocks.remove();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceException("锁操作被中断: " + lockKey);
        } finally {
            release(fullKey, token);
        }
    }

    /**
     * 在等待窗口内抢占锁。循环的退出条件是累计耗时，避免把 waitTime 误当作单次重试超时。
     */
    private boolean tryAcquire(String fullKey, String token, long waitTime, long leaseTime)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + waitTime * 1000L;
        do {
            Boolean acquired = stringRedisTemplate.opsForValue()
                    .setIfAbsent(fullKey, token, Duration.ofSeconds(leaseTime));
            if (Boolean.TRUE.equals(acquired)) {
                return true;
            }
            Thread.sleep(RETRY_INTERVAL_MILLIS);
        } while (System.currentTimeMillis() < deadline);
        return false;
    }

    /**
     * 按 token 释放锁；释放失败说明锁已被他人接管，不覆写业务结果
     */
    private void release(String fullKey, String token) {
        try {
            Long released = stringRedisTemplate.execute(UNLOCK_SCRIPT, Collections.singletonList(fullKey), token);
            if (released != null && released > 0) {
                log.debug("[Workflow] 释放分布式锁: {}", fullKey);
            }
        } catch (Exception e) {
            // 业务已执行完毕，此处失败只允许等租约自然到期，不能让异常覆盖业务结果
            log.warn("[Workflow] 释放分布式锁异常，等待租约到期自动释放: key={}, err={}", fullKey, e.getMessage());
        }
    }
}
