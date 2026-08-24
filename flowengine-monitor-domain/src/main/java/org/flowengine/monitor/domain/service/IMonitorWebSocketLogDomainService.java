package org.flowengine.monitor.domain.service;

import org.flowengine.monitor.domain.model.aggregate.MonitorWebSocketLog;
import org.flowengine.monitor.domain.vo.WebSocketLogStatsVO;

import java.util.Date;
import java.util.List;

/**
 * WebSocket日志领域服务接口
 *
 * @author weihua
 */
public interface IMonitorWebSocketLogDomainService {

    /**
     * 记录连接建立
     *
     * @param sessionId 会话ID
     * @param userId 用户ID
     * @param userName 用户账号
     * @param deptName 部门名称
     * @param ipAddress IP地址
     * @param location 登录地点
     * @param browser 浏览器
     * @param os 操作系统
     * @param deviceType 设备类型
     * @param clientKey 客户端标识
     * @param connectionType 连接类型
     * @param tenantId 租户ID
     */
    void recordConnection(String sessionId, Long userId, String userName, String deptName,
                          String ipAddress, String location, String browser, String os,
                          String deviceType, String clientKey, String connectionType, String tenantId);

    /**
     * 记录连接断开
     *
     * @param sessionId 会话ID
     * @param reason 断开原因
     */
    void recordDisconnect(String sessionId, String reason);

    /**
     * 查询用户的连接记录
     *
     * @param userId 用户ID
     * @param limit 限制条数
     * @return 连接记录列表
     */
    List<MonitorWebSocketLog> getUserConnectionHistory(Long userId, int limit);

    /**
     * 清理过期数据
     *
     * @param beforeTime 过期时间点
     * @return 删除条数
     */
    int cleanExpiredLogs(Date beforeTime);

    /**
     * 标记过期连接为离线
     *
     * @param sessionId 会话ID
     */
    void markSessionExpired(String sessionId);

    /**
     * 分页查询所有连接日志
     *
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @param userName 用户名（可选）
     * @param ipAddress IP地址（可选）
     * @return 连接日志列表
     */
    List<MonitorWebSocketLog> queryLogs(int pageNum, int pageSize, String userName, String ipAddress);

    /**
     * 统计连接数量
     *
     * @param userName 用户名（可选）
     * @param ipAddress IP地址（可选）
     * @param minuteStart 分钟开始时间（可选）
     * @param minuteEnd 分钟结束时间（可选）
     * @return 连接数量
     */
    long countLogs(String userName, String ipAddress, Date minuteStart, Date minuteEnd);

    /**
     * 获取实时统计数据
     *
     * @return 统计数据VO
     */
    WebSocketLogStatsVO getStats();
}
