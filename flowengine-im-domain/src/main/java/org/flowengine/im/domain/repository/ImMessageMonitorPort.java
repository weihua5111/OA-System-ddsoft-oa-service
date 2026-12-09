package org.flowengine.im.domain.repository;

/**
 * IM 消息发送监控端口（20261209 R6-5 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImMessageMonitorService}。
 * 这里只抽应用层实际调用的 3 个方法。
 */
public interface ImMessageMonitorPort {

    /** 记录一次发送（按用户维度计数）。 */
    void recordSend(Long userId);

    /** 记录一次发送性能（耗时与成败）。 */
    void recordSendPerformance(String msgId, String userId, String toUserId,
                               long durationMs, boolean success);

    /** 记录一次离线兜底投递。 */
    void recordOfflineFallback(String msgId, String userId);
}
