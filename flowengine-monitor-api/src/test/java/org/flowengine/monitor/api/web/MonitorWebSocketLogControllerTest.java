package org.flowengine.monitor.api.web;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.monitor.domain.model.aggregate.MonitorWebSocketLog;
import org.flowengine.monitor.domain.service.IMonitorWebSocketLogDomainService;
import org.flowengine.monitor.domain.vo.WebSocketLogStatsVO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * WebSocket日志控制器行为锁定测试。
 * 锁定：列表总数不带时间过滤（null,null）、count 毫秒时间戳到 Date 的换算与 null 保持、
 * R 包装业务码 200。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class MonitorWebSocketLogControllerTest {

    @Mock
    private IMonitorWebSocketLogDomainService webSocketLogDomainService;

    @InjectMocks
    private MonitorWebSocketLogController controller;

    @Test
    void 列表_分页透传且总数不带时间过滤() {
        List<MonitorWebSocketLog> rows = List.of(new MonitorWebSocketLog());
        when(webSocketLogDomainService.queryLogs(2, 20, "u", "ip")).thenReturn(rows);
        when(webSocketLogDomainService.countLogs("u", "ip", null, null)).thenReturn(41L);

        TableDataInfo<MonitorWebSocketLog> table = controller.list(2, 20, "u", "ip");
        assertSame(rows, table.getRows());
        assertEquals(41L, table.getTotal());
    }

    @Test
    void 计数_毫秒时间戳换算为Date() {
        when(webSocketLogDomainService.countLogs("u", "ip", new Date(1000L), new Date(2000L))).thenReturn(5L);
        R<Long> result = controller.count("u", "ip", 1000L, 2000L);
        assertEquals(200, result.getCode());
        assertEquals(5L, result.getData());
    }

    @Test
    void 计数_时间参数缺省保持null() {
        when(webSocketLogDomainService.countLogs(null, null, null, null)).thenReturn(9L);
        R<Long> result = controller.count(null, null, null, null);
        assertEquals(200, result.getCode());
        assertEquals(9L, result.getData());
        verify(webSocketLogDomainService).countLogs(null, null, null, null);
    }

    @Test
    void 统计与历史_透传领域服务() {
        WebSocketLogStatsVO stats = new WebSocketLogStatsVO();
        when(webSocketLogDomainService.getStats()).thenReturn(stats);
        assertSame(stats, controller.getStats().getData());
        assertEquals(200, controller.getStats().getCode());

        List<MonitorWebSocketLog> history = List.of(new MonitorWebSocketLog());
        when(webSocketLogDomainService.getUserConnectionHistory(9L, 50)).thenReturn(history);
        assertSame(history, controller.getHistory(9L, 50).getData());
    }
}