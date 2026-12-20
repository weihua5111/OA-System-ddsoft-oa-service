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

    /**
     * 20261219-chenweihua：分页每页条数上限。
     * <p>取 500 是因为前端「全局连接明细」实际就按 500 请求（websocket/index.vue 的
     * loadGlobalConnectionLogs），压到更小会静默少显示行；在此之上再大的 pageSize 一律截断，
     * 避免客户端直传 pageSize=100000 把整表连同 location / disconnect_reason 这类大文本一次取回。
     */
    public static final int MAX_PAGE_SIZE = 500;

    /**
     * 20261219-chenweihua：单用户连接历史条数上限。
     * <p>该接口默认 50，三个前端均无调用点（fetchWebSocketLogHistory 只有定义处），
     * 100 足以覆盖排查场景，同时堵住直传 limit 拉全表。
     */
    public static final int MAX_HISTORY_LIMIT = 100;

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
        return webSocketLogMapper.selectByUserId(userId, clamp(limit, MAX_HISTORY_LIMIT));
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
        // 20261219-chenweihua：pageSize 夹上限；pageNum<1 会算出负 OFFSET 被 PG 拒绝，
        // pageNum 很大时 (pageNum-1)*pageSize 会 int 溢出成负数，故用 long 计算后再夹回 int。
        int safePageNum = Math.max(1, pageNum);
        int safePageSize = clamp(pageSize, MAX_PAGE_SIZE);
        long offset = (long) (safePageNum - 1) * safePageSize;
        return webSocketLogMapper.selectLogsForPage((int) Math.min(offset, Integer.MAX_VALUE),
                safePageSize, userName, ipAddress);
    }

    /**
     * 20261219-chenweihua：把客户端传入的条数夹到 [1, max]。
     */
    private static int clamp(int value, int max) {
        if (value < 1) {
            return 1;
        }
        return Math.min(value, max);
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
