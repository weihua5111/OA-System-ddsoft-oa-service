package org.flowengine.common.idempotent;

/**
 * 幂等性服务接口
 *
 * <p>用于防止重复提交、重复支付等业务场景的幂等性保障。
 *
 * @author 陈伟华
 */
public interface IdempotentService {

    /**
     * 尝试获取幂等锁
     *
     * @param key          幂等Key
     * @param expireSeconds 过期时间（秒）
     * @return true=获取成功（首次请求），false=获取失败（重复请求）
     */
    boolean tryLock(String key, long expireSeconds);

    /**
     * 释放幂等锁
     *
     * @param key 幂等Key
     */
    void unlock(String key);

    /**
     * 检查是否已处理
     *
     * @param key 幂等Key
     * @return true=已处理，false=未处理
     */
    boolean isProcessed(String key);
}
