package org.flowengine.monitor.domain.service;

import org.flowengine.monitor.domain.model.vo.MonitorAlertHistoryVO;
import org.flowengine.monitor.domain.model.vo.MonitorAlertVO;

import java.util.List;

/**
 * 监控告警领域服务接口
 *
 * @author 陈伟华
 */
public interface IMonitorAlertDomainService {

    /**
     * 获取告警列表
     *
     * @param bo 查询条件
     * @return 告警列表
     */
    List<MonitorAlertVO> list(Object bo);

    /**
     * 获取告警详情
     *
     * @param id 告警ID
     * @return 告警详情
     */
    MonitorAlertVO getById(Long id);

    /**
     * 创建告警规则
     *
     * @param bo 告警信息
     * @return 是否成功
     */
    boolean createAlert(Object bo);

    /**
     * 更新告警规则
     *
     * @param bo 告警信息
     * @return 是否成功
     */
    boolean updateAlert(Object bo);

    /**
     * 删除告警规则
     *
     * @param id 告警ID
     * @return 是否成功
     */
    boolean deleteAlert(Long id);

    /**
     * 忽略告警
     *
     * @param alertHistoryId 告警历史ID
     * @param reason 忽略原因
     * @return 是否成功
     */
    boolean ignoreAlert(Long alertHistoryId, String reason);

    /**
     * 批量忽略告警
     *
     * @param alertHistoryIds 告警历史ID列表
     * @param reason 忽略原因
     * @return 影响行数
     */
    int batchIgnoreAlerts(List<Long> alertHistoryIds, String reason);

    /**
     * 获取告警历史
     *
     * @param alertId 告警ID
     * @return 告警历史列表
     */
    List<MonitorAlertHistoryVO> getAlertHistory(Long alertId);

    /**
     * 获取活跃告警
     *
     * @return 活跃告警列表
     */
    List<MonitorAlertHistoryVO> getActiveAlerts();

    /**
     * 启用告警
     *
     * @param id 告警ID
     * @return 是否成功
     */
    boolean enableAlert(Long id);

    /**
     * 禁用告警
     *
     * @param id 告警ID
     * @return 是否成功
     */
    boolean disableAlert(Long id);

    /**
     * 触发告警检测
     */
    void triggerDetection();
}
