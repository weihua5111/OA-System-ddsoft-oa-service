package org.flowengine.application.monitor.service;

import org.flowengine.application.monitor.domain.bo.AlertIgnoreBo;
import org.flowengine.application.monitor.domain.bo.MonitorAlertBo;
import org.flowengine.monitor.domain.model.vo.MonitorAlertHistoryVO;
import org.flowengine.monitor.domain.model.vo.MonitorAlertVO;

import java.util.List;

/**
 * 监控告警应用服务接口
 *
 * @author 陈伟华
 */
public interface IMonitorAlertAppService {

    /**
     * 获取告警列表
     *
     * @param bo 查询条件
     * @return 告警列表
     */
    List<MonitorAlertVO> list(MonitorAlertBo bo);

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
     * @return 影响行数
     */
    int createAlert(MonitorAlertBo bo);

    /**
     * 更新告警规则
     *
     * @param bo 告警信息
     * @return 影响行数
     */
    int updateAlert(MonitorAlertBo bo);

    /**
     * 删除告警规则
     *
     * @param id 告警ID
     * @return 影响行数
     */
    int deleteAlert(Long id);

    /**
     * 忽略告警
     *
     * @param alertHistoryId 告警历史ID
     * @param reason 忽略原因
     * @return 影响行数
     */
    int ignoreAlert(Long alertHistoryId, String reason);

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
     * @return 影响行数
     */
    int enableAlert(Long id);

    /**
     * 禁用告警
     *
     * @param id 告警ID
     * @return 影响行数
     */
    int disableAlert(Long id);

    /**
     * 触发告警检测
     */
    void triggerDetection();
}
