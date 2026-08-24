package org.flowengine.monitor.infrastructure.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.monitor.domain.model.vo.MonitorAlertHistoryVO;
import org.flowengine.monitor.domain.model.vo.MonitorAlertVO;
import org.flowengine.monitor.domain.service.IMonitorAlertDomainService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 监控告警领域服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorAlertDomainServiceImpl implements IMonitorAlertDomainService {

    @Override
    public List<MonitorAlertVO> list(Object bo) {
        log.info("Query alert list with params: {}", bo);
        return new ArrayList<>();
    }

    @Override
    public MonitorAlertVO getById(Long id) {
        log.info("Query alert by id: {}", id);
        return null;
    }

    @Override
    public boolean createAlert(Object bo) {
        log.info("Create alert with params: {}", bo);
        return true;
    }

    @Override
    public boolean updateAlert(Object bo) {
        log.info("Update alert with params: {}", bo);
        return true;
    }

    @Override
    public boolean deleteAlert(Long id) {
        log.info("Delete alert: {}", id);
        return true;
    }

    @Override
    public boolean ignoreAlert(Long alertHistoryId, String reason) {
        log.info("Ignore alert: {}, reason: {}", alertHistoryId, reason);
        return true;
    }

    @Override
    public int batchIgnoreAlerts(List<Long> alertHistoryIds, String reason) {
        log.info("Batch ignore alerts: {}, reason: {}", alertHistoryIds, reason);
        return alertHistoryIds.size();
    }

    @Override
    public List<MonitorAlertHistoryVO> getAlertHistory(Long alertId) {
        log.info("Query alert history for alert: {}", alertId);
        return new ArrayList<>();
    }

    @Override
    public List<MonitorAlertHistoryVO> getActiveAlerts() {
        log.info("Query active alerts");
        return new ArrayList<>();
    }

    @Override
    public boolean enableAlert(Long id) {
        log.info("Enable alert: {}", id);
        return true;
    }

    @Override
    public boolean disableAlert(Long id) {
        log.info("Disable alert: {}", id);
        return true;
    }

    @Override
    public void triggerDetection() {
        log.info("Trigger alert detection");
    }
}
