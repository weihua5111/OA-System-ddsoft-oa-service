package org.flowengine.monitor.infrastructure.task;

import org.flowengine.monitor.domain.service.IMonitorWebSocketLogDomainService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Calendar;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * WebSocket日志定时清理任务行为锁定测试。
 * 锁定：清理界限为当前时刻回退30天、清理失败静默吞掉不影响调度线程。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class WebSocketLogCleanupTaskTest {

    @Mock
    private IMonitorWebSocketLogDomainService webSocketLogDomainService;

    @InjectMocks
    private WebSocketLogCleanupTask task;

    @Test
    void 定时清理_界限为当前时刻回退30天() {
        long before = System.currentTimeMillis();
        task.cleanupExpiredLogs();
        long after = System.currentTimeMillis();

        ArgumentCaptor<Date> captor = ArgumentCaptor.forClass(Date.class);
        verify(webSocketLogDomainService).cleanExpiredLogs(captor.capture());
        long cutoff = captor.getValue().getTime();

        Calendar lower = Calendar.getInstance();
        lower.setTimeInMillis(before);
        lower.add(Calendar.DAY_OF_MONTH, -30);
        Calendar upper = Calendar.getInstance();
        upper.setTimeInMillis(after);
        upper.add(Calendar.DAY_OF_MONTH, -30);
        assertTrue(cutoff >= lower.getTimeInMillis());
        assertTrue(cutoff <= upper.getTimeInMillis());
    }

    @Test
    void 定时清理_领域服务异常静默吞掉() {
        when(webSocketLogDomainService.cleanExpiredLogs(any())).thenThrow(new RuntimeException("db down"));
        assertDoesNotThrow(() -> task.cleanupExpiredLogs());
    }
}