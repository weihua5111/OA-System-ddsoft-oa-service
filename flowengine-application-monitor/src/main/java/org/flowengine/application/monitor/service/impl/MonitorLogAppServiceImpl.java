package org.flowengine.application.monitor.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.monitor.service.IMonitorLogAppService;
import org.flowengine.application.monitor.domain.bo.MonitorLogBo;
import org.flowengine.monitor.domain.model.vo.MonitorLogVO;
import org.flowengine.monitor.domain.model.vo.MonitorOnlineUserVO;
import org.flowengine.monitor.domain.service.IMonitorLogDomainService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 监控日志应用服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorLogAppServiceImpl implements IMonitorLogAppService {

    private final IMonitorLogDomainService monitorLogService;

    @Override
    public List<MonitorLogVO> list(Object bo) {
        return monitorLogService.list(bo);
    }

    @Override
    public MonitorLogVO getById(Long id) {
        return monitorLogService.getById(id);
    }

    @Override
    public Map<Integer, String> getLogTypes() {
        return monitorLogService.getLogTypes();
    }

    @Override
    public String downloadLog(Long id) {
        return monitorLogService.downloadLog(id);
    }

    @Override
    public List<MonitorLogVO> listOperLogs(Object bo) {
        return monitorLogService.listOperLogs(bo);
    }

    @Override
    public MonitorLogVO getOperLogById(Long id) {
        return monitorLogService.getOperLogById(id);
    }

    @Override
    public String getLogContent(String fileName) {
        return monitorLogService.getLogContent(fileName);
    }

    @Override
    public List<String> getLogFiles() {
        return monitorLogService.getLogFiles();
    }

    @Override
    public int deleteLogs(List<Long> ids) {
        return monitorLogService.deleteLogs(ids);
    }

    @Override
    public int cleanLogs(int days) {
        return monitorLogService.cleanLogs(days);
    }

    @Override
    public List<MonitorOnlineUserVO> listOnlineUsers() {
        return monitorLogService.listOnlineUsers();
    }

    @Override
    public MonitorOnlineUserVO getOnlineUserBySessionId(String sessionId) {
        return monitorLogService.getOnlineUserBySessionId(sessionId);
    }

    @Override
    public int forceLogout(String sessionId) {
        return monitorLogService.forceLogout(sessionId);
    }

    @Override
    public int batchForceLogout(List<String> sessionIds) {
        return monitorLogService.batchForceLogout(sessionIds);
    }
}
