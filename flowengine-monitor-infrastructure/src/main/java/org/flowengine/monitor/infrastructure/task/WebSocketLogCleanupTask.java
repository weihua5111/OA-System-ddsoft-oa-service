package org.flowengine.monitor.infrastructure.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.monitor.domain.service.IMonitorWebSocketLogDomainService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Calendar;

/**
 * WebSocket连接日志定时清理任务
 * 每天凌晨2点执行，清理30天前的数据
 *
 * @author weihua
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketLogCleanupTask {

    private final IMonitorWebSocketLogDomainService webSocketLogDomainService;

    /**
     * 每天凌晨2点执行清理任务
     * 清理30天前的WebSocket连接日志
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanupExpiredLogs() {
        log.info("[WS-LOG-CLEANUP] Starting scheduled cleanup of expired WebSocket logs...");

        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_MONTH, -30);
        java.util.Date beforeTime = calendar.getTime();

        try {
            int deleted = webSocketLogDomainService.cleanExpiredLogs(beforeTime);
            log.info("[WS-LOG-CLEANUP] Cleanup completed. Deleted {} records older than {}", deleted, beforeTime);
        } catch (Exception e) {
            log.error("[WS-LOG-CLEANUP] Cleanup failed: {}", e.getMessage(), e);
        }
    }
}
