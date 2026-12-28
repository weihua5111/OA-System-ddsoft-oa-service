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

    /** 20261227-chenweihua：当前登录用户是否持有指定 Sa-Token 权限码。 */
    boolean hasPermission(String permission);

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

    /**
     * 用 Sa-Token 校验 token，返回绑定的业务 userId（第二十波 im9 端口化）。
     *
     * <p>逐字委托 {@code ImSaTokenBinder.authenticate}（真源不动，供握手回调复用），
     * 应用层不再直连 infrastructure 静态类。签名为纯 JDK 类型，符合 §2.6。</p>
     *
     * @param token         访问令牌（必填）
     * @param claimedUserId 客户端声称的 userId（可选；若提供必须与 token 一致）
     * @return 校验通过的 userId；失败返回 null
     */
    String authenticate(String token, String claimedUserId);

    /**
     * 在无 HTTP 请求上下文的通道里临时绑定 token 后执行动作
     * （第二十波 im9 端口化，逐字委托 {@code ImSaTokenBinder.runWithToken}）。
     */
    void runWithToken(String token, Runnable action);

    /**
     * {@link #runWithToken} 的有返回值版本（逐字委托 {@code ImSaTokenBinder.callWithToken}）。
     */
    <T> T callWithToken(String token, java.util.function.Supplier<T> action);
}
