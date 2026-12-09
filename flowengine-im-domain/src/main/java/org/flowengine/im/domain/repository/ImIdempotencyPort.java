package org.flowengine.im.domain.repository;

/**
 * IM 消息幂等端口（20261209 R6-5 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImIdempotencyService}
 * （Redis SETNX + 本地 TTL Set 兜底，必须留在 infrastructure）。
 * 这里只抽应用层实际调用的 4 个方法；{@code tryAcquire(String, Duration)} 重载未被应用层使用，不进端口。
 */
public interface ImIdempotencyPort {

    /**
     * 检查并设置幂等标识（实现侧默认 TTL）。
     *
     * @return true=允许处理（首次），false=重复请求
     */
    boolean tryAcquire(String clientMsgId);

    /**
     * 秒级 TTL 的幂等获取（Aspect / 监控语义：空 key 返回 false）。
     *
     * @return true=首次获得；false=重复请求
     */
    boolean tryAcquire(String key, long expireSeconds);

    /** 释放幂等标识。 */
    void release(String clientMsgId);

    /** 生成监控/业务幂等键。 */
    String generateKey(String userId, String sessionId, String msgId, String deviceId);
}
