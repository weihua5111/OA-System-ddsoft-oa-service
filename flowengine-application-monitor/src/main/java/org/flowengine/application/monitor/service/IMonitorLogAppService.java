package org.flowengine.application.monitor.service;

import org.flowengine.application.monitor.domain.bo.MonitorLogBo;
import org.flowengine.monitor.domain.model.vo.MonitorLogVO;
import org.flowengine.monitor.domain.model.vo.MonitorOnlineUserVO;

import java.util.List;
import java.util.Map;

/**
 * 监控日志应用服务接口
 *
 * @author 陈伟华
 */
public interface IMonitorLogAppService {

    /**
     * 获取日志列表
     *
     * @param bo 查询条件
     * @return 日志列表
     */
    List<MonitorLogVO> list(Object bo);

    /**
     * 获取日志详情
     *
     * @param id 日志ID
     * @return 日志详情
     */
    MonitorLogVO getById(Long id);

    /**
     * 获取日志类型列表
     *
     * @return 日志类型Map
     */
    Map<Integer, String> getLogTypes();

    /**
     * 下载日志文件
     *
     * @param id 日志ID
     * @return 日志文件路径
     */
    String downloadLog(Long id);

    /**
     * 获取操作日志列表
     *
     * @param bo 查询条件
     * @return 操作日志列表
     */
    List<MonitorLogVO> listOperLogs(Object bo);

    /**
     * 获取操作日志详情
     *
     * @param id 日志ID
     * @return 操作日志详情
     */
    MonitorLogVO getOperLogById(Long id);

    /**
     * 获取日志文件内容
     *
     * @param fileName 文件名
     * @return 日志文件内容
     */
    String getLogContent(String fileName);

    /**
     * 获取日志文件列表
     *
     * @return 日志文件列表
     */
    List<String> getLogFiles();

    /**
     * 删除日志
     *
     * @param ids 日志ID列表
     * @return 影响行数
     */
    int deleteLogs(List<Long> ids);

    /**
     * 清理日志
     *
     * @param days 天数
     * @return 影响行数
     */
    int cleanLogs(int days);

    /**
     * 获取在线用户列表
     *
     * @return 在线用户列表
     */
    List<MonitorOnlineUserVO> listOnlineUsers();

    /**
     * 根据会话ID获取在线用户
     *
     * @param sessionId 会话ID
     * @return 在线用户信息
     */
    MonitorOnlineUserVO getOnlineUserBySessionId(String sessionId);

    /**
     * 强制用户下线
     *
     * @param sessionId 会话ID
     * @return 影响行数
     */
    int forceLogout(String sessionId);

    /**
     * 批量强制用户下线
     *
     * @param sessionIds 会话ID列表
     * @return 影响行数
     */
    int batchForceLogout(List<String> sessionIds);
}
