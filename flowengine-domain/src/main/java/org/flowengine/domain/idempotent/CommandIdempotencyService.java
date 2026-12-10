package org.flowengine.domain.idempotent;

/**
 * 幂等性服务接口
 * 用于保证分布式环境下的幂等操作
 *
 * ：幂等性服务接口
 */
public interface CommandIdempotencyService {

    /**
     * 检查并锁定操作
     *
     * @param idempotentKey 幂等键
     * @param expireSeconds 锁定过期秒数
     * @return true 如果成功获取锁，false 如果已存在
     */
    boolean tryLock(String idempotentKey, long expireSeconds);

    /**
     * 释放锁定
     *
     * @param idempotentKey 幂等键
     */
    void releaseLock(String idempotentKey);

    /**
     * 检查是否已处理
     *
     * @param idempotentKey 幂等键
     * @return true 如果已处理
     */
    boolean isProcessed(String idempotentKey);

    /**
     * 标记为已处理
     *
     * @param idempotentKey 幂等键
     * @param result 处理结果
     * @param ttlSeconds TTL秒数
     */
    void markProcessed(String idempotentKey, String result, long ttlSeconds);
}
