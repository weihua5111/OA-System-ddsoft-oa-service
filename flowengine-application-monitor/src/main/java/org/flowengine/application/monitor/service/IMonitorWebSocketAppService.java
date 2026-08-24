package org.flowengine.application.monitor.service;

import org.flowengine.monitor.domain.model.vo.WebSocketStatsVO;

/**
 * WebSocket监控应用服务接口
 *
 * @author 陈伟华
 */
public interface IMonitorWebSocketAppService {

    /**
     * 获取WebSocket连接统计
     *
     * @return WebSocket统计
     */
    WebSocketStatsVO getStats();

    /**
     * 清理所有WebSocket连接
     *
     * @return 清理结果
     */
    String cleanup();

    /**
     * 清理指定用户的WebSocket连接
     *
     * @param userId 用户ID
     * @return 清理结果
     */
    String cleanupByUserId(Long userId);

    /**
     * 清理空闲WebSocket连接
     *
     * @param idleTimeoutSeconds 空闲超时时间（秒）
     * @return 清理的连接数
     */
    int cleanupIdleConnections(long idleTimeoutSeconds);
}
