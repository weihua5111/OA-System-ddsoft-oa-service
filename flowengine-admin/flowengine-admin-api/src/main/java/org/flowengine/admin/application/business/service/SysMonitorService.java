package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.SysMonitorAlert;
import org.flowengine.admin.domain.model.business.entity.SysMonitorCleanupHistory;
import org.flowengine.admin.domain.model.business.entity.SysMonitorConfig;

import java.util.List;
import java.util.Map;

public interface SysMonitorService {

    SysMonitorConfig getConfig();

    boolean saveConfig(SysMonitorConfig config);

    Map<String, Object> getSystemInfo();

    Map<String, Object> getResourceStats();

    List<SysMonitorCleanupHistory> getCleanupHistory();

    List<SysMonitorAlert> getAlerts();

    List<SysMonitorAlert> getUnresolvedAlerts();

    boolean resolveAlert(Long id);

    boolean clearAllAlerts();

    boolean triggerCleanup();

    boolean recordCleanup(String cleanupType, int beforeThreads, int afterThreads, long beforeMem, long afterMem);
}
