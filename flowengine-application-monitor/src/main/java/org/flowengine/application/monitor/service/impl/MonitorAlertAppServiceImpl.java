package org.flowengine.application.monitor.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.monitor.service.IMonitorAlertAppService;
import org.flowengine.application.monitor.domain.bo.AlertIgnoreBo;
import org.flowengine.application.monitor.domain.bo.MonitorAlertBo;
import org.flowengine.monitor.domain.model.vo.MonitorAlertHistoryVO;
import org.flowengine.monitor.domain.model.vo.MonitorAlertVO;
import org.flowengine.monitor.domain.service.IMonitorAlertDomainService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 监控告警应用服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorAlertAppServiceImpl implements IMonitorAlertAppService {

    private final IMonitorAlertDomainService monitorAlertService;

    @Override
    public List<MonitorAlertVO> list(MonitorAlertBo bo) {
        return monitorAlertService.list(bo);
    }

    @Override
    public MonitorAlertVO getById(Long id) {
        return monitorAlertService.getById(id);
    }

    @Override
    public int createAlert(MonitorAlertBo bo) {
        return monitorAlertService.createAlert(bo) ? 1 : 0;
    }

    @Override
    public int updateAlert(MonitorAlertBo bo) {
        return monitorAlertService.updateAlert(bo) ? 1 : 0;
    }

    @Override
    public int deleteAlert(Long id) {
        return monitorAlertService.deleteAlert(id) ? 1 : 0;
    }

    @Override
    public int ignoreAlert(Long alertHistoryId, String reason) {
        return monitorAlertService.ignoreAlert(alertHistoryId, reason) ? 1 : 0;
    }

    @Override
    public int batchIgnoreAlerts(List<Long> alertHistoryIds, String reason) {
        return monitorAlertService.batchIgnoreAlerts(alertHistoryIds, reason);
    }

    @Override
    public List<MonitorAlertHistoryVO> getAlertHistory(Long alertId) {
        return monitorAlertService.getAlertHistory(alertId);
    }

    @Override
    public List<MonitorAlertHistoryVO> getActiveAlerts() {
        return monitorAlertService.getActiveAlerts();
    }

    @Override
    public int enableAlert(Long id) {
        return monitorAlertService.enableAlert(id) ? 1 : 0;
    }

    @Override
    public int disableAlert(Long id) {
        return monitorAlertService.disableAlert(id) ? 1 : 0;
    }

    @Override
    public void triggerDetection() {
        monitorAlertService.triggerDetection();
    }
}
