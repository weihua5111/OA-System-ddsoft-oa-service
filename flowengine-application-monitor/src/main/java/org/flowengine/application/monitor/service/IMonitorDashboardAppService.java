package org.flowengine.application.monitor.service;

import org.flowengine.monitor.domain.model.vo.CacheInfoVO;
import org.flowengine.monitor.domain.model.vo.ConnectionPoolStatsVO;
import org.flowengine.monitor.domain.model.vo.MonitorDashboardVO;
import org.flowengine.monitor.domain.model.vo.SystemHealthVO;

import java.util.Map;

/**
 * 监控仪表盘应用服务接口
 *
 * @author 陈伟华
 */
public interface IMonitorDashboardAppService {

    /**
     * 获取监控仪表盘数据
     *
     * @return 仪表盘数据
     */
    MonitorDashboardVO getDashboard();

    /**
     * 获取系统状态
     *
     * @return 系统状态信息
     */
    Map<String, Object> getStatus();

    /**
     * 获取系统健康状态
     *
     * @return 系统健康状态
     */
    SystemHealthVO getHealth();

    /**
     * 获取JVM内存信息
     *
     * @return JVM内存信息
     */
    Map<String, Object> getJvmMemory();

    /**
     * 获取GC信息
     *
     * @return GC信息
     */
    Map<String, Object> getJvmGc();

    /**
     * 获取数据库连接池统计
     *
     * @return 连接池统计信息
     */
    ConnectionPoolStatsVO getConnectionPoolStats();

    /**
     * 获取线程统计
     *
     * @return 线程统计信息
     */
    Map<String, Object> getThreadStats();

    /**
     * 获取缓存信息
     *
     * @return 缓存信息
     */
    CacheInfoVO getCacheInfo();

    /**
     * 获取Redis缓存信息
     *
     * @return Redis缓存信息
     */
    CacheInfoVO getRedisCacheInfo();

    /**
     * 获取本地缓存信息
     *
     * @return 本地缓存信息
     */
    CacheInfoVO getLocalCacheInfo();

    /**
     * 执行清理操作
     */
    void cleanup();

    /**
     * 清理空闲线程
     *
     * @return 清理的线程数
     */
    int cleanupIdleThreads();

    /**
     * 清理空闲连接
     */
    void cleanupIdleConnections();
}
