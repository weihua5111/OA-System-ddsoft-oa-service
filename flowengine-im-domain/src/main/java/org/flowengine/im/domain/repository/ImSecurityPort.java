package org.flowengine.im.domain.repository;

/**
 * IM 安全与限流端口（20261209 R6-1 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImSecurityUtil}，
 * 使 application 模块跨层依赖 infrastructure。实现依赖 Sa-Token / Redis / LoginHelper，
 * 必须留在 infrastructure，因此把应用层实际用到的 6 个方法抽成本端口，
 * 实现类 {@code ImSecurityUtil} 改为 {@code implements ImSecurityPort}。
 *
 * <p>方法集取应用层实际调用到的最小子集（35 个文件实测）：
 * {@code getCurrentUserId} 24 处、{@code getCurrentUserIdString} 8 处、
 * {@code getCurrentUsername} 5 处、{@code tryLock} 2 处、{@code unlock} 2 处、
 * {@code isRateLimited} 1 处。实现类上未被应用层调用的其余方法保持原样，不进端口。
 */
public interface ImSecurityPort {

    /** 获取当前登录用户 ID，取不到返回 {@code null}（不抛异常）。 */
    Long getCurrentUserId();

    /** 获取当前登录用户 ID 的字符串形式，未登录返回空串。 */
    String getCurrentUserIdString();

    /** 获取当前登录用户名，异常时返回 {@code "anonymous"}。 */
    String getCurrentUsername();

    /**
     * 滑动窗口限流判定。
     *
     * @param key           限流 key
     * @param maxRequests   窗口内最大请求数
     * @param windowSeconds 窗口秒数
     * @return {@code true} 表示已被限流
     */
    boolean isRateLimited(String key, int maxRequests, int windowSeconds);

    /**
     * 尝试获取分布式锁。
     *
     * @param key           锁 key（不含前缀）
     * @param expireSeconds 锁过期秒数
     * @param waitSeconds   最长等待秒数
     * @return 锁值；获取失败返回 {@code null}
     */
    String tryLock(String key, int expireSeconds, int waitSeconds);

    /**
     * 释放分布式锁（简化版，凭锁值反查锁 key）。
     *
     * @param lockValue {@link #tryLock} 返回的锁值
     */
    void unlock(String lockValue);
}
