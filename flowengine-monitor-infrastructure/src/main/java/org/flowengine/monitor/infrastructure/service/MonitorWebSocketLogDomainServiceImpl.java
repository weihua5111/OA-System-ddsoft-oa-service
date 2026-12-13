package org.flowengine.monitor.infrastructure.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.monitor.domain.model.aggregate.MonitorWebSocketLog;
import org.flowengine.monitor.domain.service.IMonitorWebSocketLogDomainService;
import org.flowengine.monitor.domain.vo.WebSocketLogStatsVO;
import org.flowengine.monitor.infrastructure.persistence.converter.MonitorWebSocketLogConverter;
import org.flowengine.monitor.infrastructure.persistence.mapper.MonitorWebSocketLogMapper;
import org.flowengine.monitor.infrastructure.persistence.po.MonitorWebSocketLogPO;
import org.springframework.stereotype.Service;

import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * WebSocket日志领域服务实现
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorWebSocketLogDomainServiceImpl implements IMonitorWebSocketLogDomainService {

    private final MonitorWebSocketLogMapper webSocketLogMapper;

    @Override
    public void recordConnection(String sessionId, Long userId, String userName, String deptName,
                                String ipAddress, String location, String browser, String os,
                                String deviceType, String clientKey, String connectionType, String tenantId) {
        try {
            MonitorWebSocketLog wsLog = new MonitorWebSocketLog();
            wsLog.setSessionId(sessionId);
            wsLog.setUserId(userId);
            wsLog.setUserName(userName);
            wsLog.setDeptName(deptName);
            wsLog.setIpAddress(ipAddress);
            wsLog.setLocation(location);
            wsLog.setBrowser(browser);
            wsLog.setOs(os);
            wsLog.setDeviceType(deviceType);
            wsLog.setClientKey(clientKey);
            wsLog.setConnectionType(connectionType);
            // 20261212-chenweihua 上线缺省（ONLINE+当前时间）委托实体，判定单一真源
            wsLog.markConnected();
            wsLog.setTenantId(tenantId);

            // M4 monitor 批：CRUD 改挂 PO，实体经转换器出入（列集与填充策略逐字一致，SQL 不变）
            MonitorWebSocketLogPO po = MonitorWebSocketLogConverter.toPO(wsLog);
            webSocketLogMapper.insert(po);
            MonitorWebSocketLogConverter.copyBackToDomain(po, wsLog);
            log.debug("[WS-LOG] Record connection: sessionId={}, userId={}, userName={}", sessionId, userId, userName);
        } catch (Exception e) {
            log.error("[WS-LOG] Failed to record connection: sessionId={}, error={}", sessionId, e.getMessage());
        }
    }

    @Override
    public void recordDisconnect(String sessionId, String reason) {
        try {
            Date now = new Date();
            MonitorWebSocketLog wsLog = webSocketLogMapper.selectBySessionIdOnline(sessionId);
            if (wsLog != null) {
                long durationSeconds = wsLog.durationSecondsAt(now);
                webSocketLogMapper.updateDisconnectInfo(sessionId, now, durationSeconds, reason, "OFFLINE", now);
                log.debug("[WS-LOG] Record disconnect: sessionId={}, reason={}, duration={}s", sessionId, reason, durationSeconds);
            }
        } catch (Exception e) {
            log.error("[WS-LOG] Failed to record disconnect: sessionId={}, error={}", sessionId, e.getMessage());
        }
    }

    @Override
    public List<MonitorWebSocketLog> getUserConnectionHistory(Long userId, int limit) {
        return webSocketLogMapper.selectByUserId(userId, limit);
    }

    @Override
    public int cleanExpiredLogs(Date beforeTime) {
        try {
            int deleted = webSocketLogMapper.deleteOldLogs(beforeTime);
            log.info("[WS-LOG] Cleaned {} expired log records before {}", deleted, beforeTime);
            return deleted;
        } catch (Exception e) {
            log.error("[WS-LOG] Failed to clean expired logs: {}", e.getMessage());
            return 0;
        }
    }

    @Override
    public void markSessionExpired(String sessionId) {
        recordDisconnect(sessionId, "EXPIRED");
    }

    @Override
    public List<MonitorWebSocketLog> queryLogs(int pageNum, int pageSize, String userName, String ipAddress) {
        int offset = (pageNum - 1) * pageSize;
        return webSocketLogMapper.selectLogsForPage(offset, pageSize, userName, ipAddress);
    }

    @Override
    public long countLogs(String userName, String ipAddress, Date minuteStart, Date minuteEnd) {
        return webSocketLogMapper.countLogs(userName, ipAddress, minuteStart, minuteEnd);
    }

    @Override
    public WebSocketLogStatsVO getStats() {
        WebSocketLogStatsVO stats = new WebSocketLogStatsVO();
        Date todayStart = getTodayStart();

        stats.setOnlineCount(webSocketLogMapper.countOnlineConnections());
        stats.setOnlineUserCount(webSocketLogMapper.countOnlineUsers());
        stats.setOnlineIpCount(webSocketLogMapper.countOnlineIps());
        stats.setTodayTotalCount(webSocketLogMapper.countTodayTotalConnections(todayStart));
        stats.setTodayOnlineUserCount(webSocketLogMapper.countTodayOnlineUsers(todayStart));
        stats.setTodayDisconnectCount(webSocketLogMapper.countTodayDisconnections(todayStart));

        return stats;
    }

    private Date getTodayStart() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }
}
