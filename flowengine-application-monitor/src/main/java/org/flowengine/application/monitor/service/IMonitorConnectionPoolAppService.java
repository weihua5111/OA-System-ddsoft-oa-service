package org.flowengine.application.monitor.service;

import org.flowengine.monitor.domain.model.vo.ConnectionPoolStatsVO;

import java.util.List;

/**
 * 连接池监控应用服务接口
 *
 * @author 陈伟华
 */
public interface IMonitorConnectionPoolAppService {

    /**
     * 获取所有连接池统计信息
     *
     * @return 连接池统计列表
     */
    List<ConnectionPoolStatsVO> getStats();

    /**
     * 获取指定连接池统计信息
     *
     * @param poolName 连接池名称
     * @return 连接池统计
     */
    ConnectionPoolStatsVO getStatsByName(String poolName);

    /**
     * 清理所有连接池
     *
     * @return 清理结果
     */
    String cleanup();

    /**
     * 清理指定连接池
     *
     * @param poolName 连接池名称
     * @return 清理结果
     */
    String cleanupByName(String poolName);
}
