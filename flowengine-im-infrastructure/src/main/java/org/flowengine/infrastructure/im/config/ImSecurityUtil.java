package org.flowengine.infrastructure.im.config;

import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IM安全工具类
 * <p>
 * 功能说明：
 * 1. 获取当前登录用户信息
 * 2. 分布式锁管理
 * 3. 限流控制
 * 4. 操作日志记录
 * <p>
 * 注意：
 * - Sa-Token 已集成，使用 LoginHelper.getUserId() 获取用户ID
 * - 分布式锁使用 Redis 实现
 * - 限流使用滑动窗口算法
 *
 * <p>20261209 R6-1 端口化：本类实现 {@link ImSecurityPort}，应用层改注入端口而非本类，
 * 使 application 模块不再跨层依赖 infrastructure。方法签名与行为一字未改。
 */
@Slf4j
@Component
public class ImSecurityUtil implements ImSecurityPort {

    /** Redis 锁前缀 */
    private static final String LOCK_PREFIX = "im:lock:";

    /** 锁值到锁Key的映射存储前缀 */
    private static final String LOCK_VALUE_TO_KEY_PREFIX = "im:lock:value-to-key:";

    /** Lua 脚本：原子性释放锁（只有锁值匹配时才删除） */
    private static final String UNLOCK_SCRIPT =
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                    "return redis.call('del', KEYS[1]) " +
                    "else " +
                    "return 0 " +
                    "end";

    /** 操作日志存储（内存版，生产环境建议使用数据库） */
    private final Map<String, Map<String, Object>> operationLogs = new ConcurrentHashMap<>();

    /** Redis 模板 */
    @Autowired(required = false)
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 获取当前登录用户ID
     */
    public Long getCurrentUserId() {
        try {
            // 优先从 Redis 获取完整 LoginUser，避免 JWT 模式下 getExtra() 返回 null
            org.flowengine.common.core.domain.model.LoginUser loginUser = org.flowengine.common.satoken.utils.LoginHelper.getLoginUser();
            if (loginUser != null) {
                return loginUser.getUserId();
            }
            // Fallback: 使用 StpUtil 直接获取（可能返回 null）
            return org.flowengine.common.satoken.utils.LoginHelper.getUserId();
        } catch (Exception e) {
            log.warn("[Security] 获取用户ID失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 获取当前登录用户ID，如果未登录则抛出异常
     * @return 用户ID
     * @throws IllegalStateException 用户未登录
     */
    public Long getCurrentUserIdOrThrow() {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new IllegalStateException("用户未登录或登录已过期");
        }
        return userId;
    }

    /**
     * 获取当前登录用户ID字符串
     */
    public String getCurrentUserIdString() {
        Long userId = getCurrentUserId();
        return userId != null ? String.valueOf(userId) : "";
    }

    /**
     * 获取当前登录用户名
     */
    public String getCurrentUsername() {
        try {
            return LoginHelper.getUsername();
        } catch (Exception e) {
            return "anonymous";
        }
    }

    /**
     * 检查用户是否已登录
     */
    public boolean isLogin() {
        try {
            return StpUtil.isLogin();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 检查用户是否有指定权限（20261227-chenweihua：统一委托 LoginHelper，
     * 与 @SaCheckPermission 同源，含超管 *:*:* 兼容覆写）。
     */
    @Override
    public boolean hasPermission(String permission) {
        return LoginHelper.hasPermission(permission);
    }

    // ========== 分布式锁（Redis实现） ==========

    /**
     * 尝试获取锁（Redis分布式锁）
     *
     * @param key           锁key（不含前缀，前缀由系统自动添加）
     * @param expireSeconds 过期秒数
     * @param waitSeconds   等待秒数
     * @return 锁值（成功）或null（失败）
     */
    public String tryLock(String key, int expireSeconds, int waitSeconds) {
        if (stringRedisTemplate == null) {
            log.warn("[Security] RedisTemplate 未注入，无法使用分布式锁");
            return null;
        }

        String lockKey = LOCK_PREFIX + key;
        String lockValue = UUID.randomUUID().toString();
        long startTime = System.currentTimeMillis();
        long maxWaitMs = waitSeconds * 1000L;

        while (System.currentTimeMillis() - startTime < maxWaitMs) {
            Boolean success = stringRedisTemplate.opsForValue()
                    .setIfAbsent(lockKey, lockValue, java.time.Duration.ofSeconds(expireSeconds));

            if (Boolean.TRUE.equals(success)) {
                log.debug("[Security] Lock acquired: key={}, value={}", lockKey, lockValue);
                // 存储 lockValue -> lockKey 的映射，供简化版 unlock(lockValue) 使用
                storeLockKey(lockKey, lockValue);
                return lockValue;
            }

            try {
                java.util.concurrent.TimeUnit.MILLISECONDS.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }

        log.warn("[Security] Lock acquire timeout: key={}", lockKey);
        return null;
    }

    /**
     * 释放锁（Redis分布式锁，Lua脚本保证原子性）
     *
     * @param key       锁key（不含前缀）
     * @param lockValue 锁值（tryLock返回的值）
     */
    public void unlock(String key, String lockValue) {
        if (stringRedisTemplate == null) {
            log.warn("[Security] RedisTemplate 未注入，无法释放分布式锁");
            return;
        }

        if (lockValue == null) {
            log.warn("[Security] Lock value is null, skip unlock: key={}", key);
            return;
        }

        String lockKey = LOCK_PREFIX + key;

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptText(UNLOCK_SCRIPT);
        script.setResultType(Long.class);

        try {
            Long result = stringRedisTemplate.execute(script, Collections.singletonList(lockKey), lockValue);
            if (result != null && result > 0) {
                log.debug("[Security] Lock released: key={}, value={}", lockKey, lockValue);
            } else {
                log.warn("[Security] Lock release failed (not owned or expired): key={}, value={}", lockKey, lockValue);
            }
        } catch (Exception e) {
            log.error("[Security] Lock release error: key={}, value={}, error={}", lockKey, lockValue, e.getMessage());
        }
    }

    /**
     * 释放锁（简化版，只传 lockValue）
     * <p>
     * 原理：从 Redis 中查找 lockValue 对应的 lockKey
     * 需要先调用 storeLockKey() 存储映射，或使用完整版 unlock(key, lockValue)
     *
     * @param lockValue 锁值（tryLock 返回的值）
     */
    public void unlock(String lockValue) {
        if (stringRedisTemplate == null) {
            log.warn("[Security] RedisTemplate 未注入，无法释放分布式锁");
            return;
        }

        if (lockValue == null) {
            log.warn("[Security] Lock value is null, skip unlock");
            return;
        }

        // 从 Redis 中查找 lockKey
        String lockKey = findLockKeyByValue(lockValue);
        if (lockKey == null) {
            log.warn("[Security] Lock key not found for value: {}", lockValue);
            return;
        }

        // 执行解锁
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptText(UNLOCK_SCRIPT);
        script.setResultType(Long.class);

        try {
            Long result = stringRedisTemplate.execute(script, Collections.singletonList(lockKey), lockValue);
            if (result != null && result > 0) {
                log.debug("[Security] Lock released: key={}", lockKey);
                // 清理映射
                removeLockKeyMapping(lockValue);
            } else {
                log.warn("[Security] Lock release failed: key={}", lockKey);
            }
        } catch (Exception e) {
            log.error("[Security] Lock release error: key={}, error={}", lockKey, e.getMessage());
        }
    }

    /**
     * 存储锁的 key-value 映射（供 unlock(String lockValue) 使用）
     * <p>
     * 在调用 tryLock 后，如果需要使用简化版 unlock(lockValue)，需要先调用此方法存储映射
     *
     * @param lockKey   完整的锁 key（包含前缀）
     * @param lockValue 锁值
     */
    public void storeLockKey(String lockKey, String lockValue) {
        if (stringRedisTemplate == null || lockKey == null || lockValue == null) {
            return;
        }
        try {
            stringRedisTemplate.opsForHash().put(LOCK_VALUE_TO_KEY_PREFIX, lockValue, lockKey);
            stringRedisTemplate.expire(LOCK_VALUE_TO_KEY_PREFIX, java.time.Duration.ofHours(1));
        } catch (Exception e) {
            log.warn("[Security] Store lock key mapping failed: {}", e.getMessage());
        }
    }

    /**
     * 根据 lockValue 查找 lockKey
     */
    private String findLockKeyByValue(String lockValue) {
        if (stringRedisTemplate == null) {
            return null;
        }
        try {
            Object key = stringRedisTemplate.opsForHash().get(LOCK_VALUE_TO_KEY_PREFIX, lockValue);
            return key != null ? key.toString() : null;
        } catch (Exception e) {
            log.warn("[Security] Find lock key by value failed: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 移除 lockValue 到 lockKey 的映射
     */
    private void removeLockKeyMapping(String lockValue) {
        if (stringRedisTemplate == null || lockValue == null) {
            return;
        }
        try {
            stringRedisTemplate.opsForHash().delete(LOCK_VALUE_TO_KEY_PREFIX, lockValue);
        } catch (Exception e) {
            log.warn("[Security] Remove lock key mapping failed: {}", e.getMessage());
        }
    }

    // ========== 限流 ==========

    /**
     * 检查是否被限流（滑动窗口算法）
     *
     * @param userId        用户ID
     * @param maxRequests   最大请求数
     * @param windowSeconds 时间窗口秒数
     * @return true=被限流，false=正常
     */
    public boolean isRateLimited(String userId, int maxRequests, int windowSeconds) {
        return isRateLimited(userId, maxRequests, windowSeconds, 0);
    }

    /**
     * 检查是否被限流（带等待）
     *
     * @param key           限流key
     * @param maxRequests   最大请求数
     * @param windowSeconds 时间窗口秒数
     * @param waitSeconds   等待秒数
     * @return true=被限流，false=正常
     */
    public boolean isRateLimited(String key, int maxRequests, int windowSeconds, int waitSeconds) {
        if (key == null || key.isBlank() || maxRequests <= 0 || windowSeconds <= 0) {
            return false;
        }
        // Redis 固定窗口计数；Redis 不可用时不限流（降级放行并打日志）
        if (stringRedisTemplate == null) {
            log.warn("[Security] Redis 未注入，限流降级为放行: key={}", key);
            return false;
        }
        String redisKey = "im:rate:" + key;
        try {
            Long count = stringRedisTemplate.opsForValue().increment(redisKey);
            if (count != null && count == 1L) {
                stringRedisTemplate.expire(redisKey, java.time.Duration.ofSeconds(windowSeconds));
            }
            if (count != null && count > maxRequests) {
                // 非阻塞：不再 Thread.sleep 惩罚调用线程；由调用方退避/返回限流错误
                if (waitSeconds > 0) {
                    log.debug("[Security] 限流命中（忽略 waitSeconds={} 阻塞）: key={}, count={}",
                            waitSeconds, key, count);
                }
                return true;
            }
            return false;
        } catch (Exception e) {
            log.warn("[Security] 限流检查失败，降级放行: key={}, err={}", key, e.getMessage());
            return false;
        }
    }

    // ========== 操作日志 ==========

    /**
     * 记录操作日志
     *
     * @param userId    用户ID
     * @param operation 操作类型
     * @param detail    详情
     * @param result    结果
     */
    public void logOperation(String userId, String operation, String detail, String result) {
        String logKey = String.format("im_op_%s_%s_%d",
                userId, operation, System.currentTimeMillis() / 1000);
        operationLogs.put(logKey, Map.of(
                "userId", userId,
                "operation", operation,
                "detail", detail,
                "result", result,
                "timestamp", System.currentTimeMillis()
        ));

        // 限制日志数量
        if (operationLogs.size() > 10000) {
            // 清理一半
            String[] keys = operationLogs.keySet().toArray(new String[0]);
            for (int i = 0; i < keys.length / 2; i++) {
                operationLogs.remove(keys[i]);
            }
        }

        log.debug("[Security] Operation logged: userId={}, operation={}", userId, operation);
    }

    /**
     * 获取用户的操作日志（读内存环形缓冲；生产环境建议改落库）
     */
    public Map<String, Object> getUserOperationLogs(String userId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        java.util.List<Map<String, Object>> matched = new java.util.ArrayList<>();
        if (userId != null && !userId.isBlank()) {
            for (Map.Entry<String, Map<String, Object>> e : operationLogs.entrySet()) {
                Map<String, Object> row = e.getValue();
                if (row == null) continue;
                if (!userId.equals(String.valueOf(row.get("userId")))) continue;
                matched.add(row);
            }
            matched.sort((a, b) -> Long.compare(
                    ((Number) b.getOrDefault("timestamp", 0L)).longValue(),
                    ((Number) a.getOrDefault("timestamp", 0L)).longValue()));
            if (matched.size() > safeLimit) {
                matched = matched.subList(0, safeLimit);
            }
        }
        return Map.of(
                "userId", userId == null ? "" : userId,
                "limit", safeLimit,
                "count", matched.size(),
                "logs", matched,
                "storage", "memory"
        );
    }

    // ========== 第二十波 im9：ImSaTokenBinder 三个静态入口按端口暴露 ==========
    // 真源仍是 ImSaTokenBinder（infrastructure 内部与 WebTransport 回调仍在直用），
    // 这里只做同义转发，令应用层经 ImSecurityPort 调用，不再跨模块引用 infra 静态类。

    @Override
    public String authenticate(String token, String claimedUserId) {
        return ImSaTokenBinder.authenticate(token, claimedUserId);
    }

    @Override
    public void runWithToken(String token, Runnable action) {
        ImSaTokenBinder.runWithToken(token, action);
    }

    @Override
    public <T> T callWithToken(String token, java.util.function.Supplier<T> action) {
        return ImSaTokenBinder.callWithToken(token, action);
    }
}
