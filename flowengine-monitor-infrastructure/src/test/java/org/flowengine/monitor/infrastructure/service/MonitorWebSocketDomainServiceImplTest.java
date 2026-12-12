package org.flowengine.monitor.infrastructure.service;

import org.flowengine.common.websocket.dto.SessionMetadata;
import org.flowengine.common.websocket.holder.WebSocketSessionHolder;
import org.flowengine.common.websocket.monitor.WebSocketMonitor;
import org.flowengine.monitor.domain.model.vo.WebSocketStatsVO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * WebSocket监控领域服务行为锁定测试。
 * 锁定：错误数=发送失败+传输错误、单用户连接取最大值、单IP连接沿用总活跃数（存量简化口径）、
 * 清理只关开放会话且关闭失败不计数、返回文案逐字。
 */
@Tag("dev")
@Tag("local")
class MonitorWebSocketDomainServiceImplTest {

    private final MonitorWebSocketDomainServiceImpl service = new MonitorWebSocketDomainServiceImpl();

    private WebSocketMonitor.WebSocketStats stats(long total, long current, long sent, long received,
                                                 long sendFailures, long transportErrors) {
        WebSocketMonitor.WebSocketStats stats = new WebSocketMonitor.WebSocketStats();
        stats.getTotalConnections().set(total);
        stats.getCurrentConnections().set(current);
        stats.getMessagesSent().set(sent);
        stats.getMessagesReceived().set(received);
        stats.getSendFailures().set(sendFailures);
        stats.getTransportErrors().set(transportErrors);
        return stats;
    }

    @Test
    void 统计装配_错误数为发送失败加传输错误且空闲与上限恒零() {
        try (MockedStatic<WebSocketMonitor> monitor = mockStatic(WebSocketMonitor.class);
             MockedStatic<WebSocketSessionHolder> holder = mockStatic(WebSocketSessionHolder.class)) {
            monitor.when(WebSocketMonitor::getStats).thenReturn(stats(100, 8, 30, 40, 2, 3));
            holder.when(WebSocketSessionHolder::getSessionsAll).thenReturn(Set.of());

            WebSocketStatsVO vo = service.getStats();

            assertEquals(100L, vo.getTotalConnections());
            assertEquals(8L, vo.getActiveConnections());
            assertEquals(0L, vo.getIdleConnections());
            assertEquals(0L, vo.getMaxConnections());
            assertEquals(30L, vo.getMessagesSent());
            assertEquals(40L, vo.getMessagesReceived());
            assertEquals(5L, vo.getErrorCount());
            assertEquals(0L, vo.getCurrentUserConnections());
            // 存量简化口径：单IP最大连接数直接取当前总连接数
            assertEquals(8L, vo.getCurrentIpConnections());
        }
    }

    @Test
    void 统计装配_单用户连接数取所有用户中的最大值() {
        try (MockedStatic<WebSocketMonitor> monitor = mockStatic(WebSocketMonitor.class);
             MockedStatic<WebSocketSessionHolder> holder = mockStatic(WebSocketSessionHolder.class)) {
            monitor.when(WebSocketMonitor::getStats).thenReturn(stats(0, 10, 0, 0, 0, 0));
            holder.when(WebSocketSessionHolder::getSessionsAll).thenReturn(Set.of(1L, 2L, 3L));
            holder.when(() -> WebSocketSessionHolder.getSessionsForUser(1L))
                    .thenReturn(List.of(mock(WebSocketSession.class), mock(WebSocketSession.class)));
            holder.when(() -> WebSocketSessionHolder.getSessionsForUser(2L))
                    .thenReturn(List.of(mock(WebSocketSession.class), mock(WebSocketSession.class),
                            mock(WebSocketSession.class), mock(WebSocketSession.class), mock(WebSocketSession.class)));
            holder.when(() -> WebSocketSessionHolder.getSessionsForUser(3L))
                    .thenReturn(List.of(mock(WebSocketSession.class)));

            assertEquals(5L, service.getStats().getCurrentUserConnections());
        }
    }

    @Test
    void 每分钟计数_记录连接后当前分钟计数至少为一() {
        // 静态分钟计数器跨用例共享，只断言相对下界；跨分钟瞬间重试避免偶发
        for (int attempt = 0; attempt < 3; attempt++) {
            long minuteBefore = System.currentTimeMillis() / 60000;
            MonitorWebSocketDomainServiceImpl.recordConnection();
            try (MockedStatic<WebSocketMonitor> monitor = mockStatic(WebSocketMonitor.class);
                 MockedStatic<WebSocketSessionHolder> holder = mockStatic(WebSocketSessionHolder.class)) {
                monitor.when(WebSocketMonitor::getStats).thenReturn(stats(0, 0, 0, 0, 0, 0));
                holder.when(WebSocketSessionHolder::getSessionsAll).thenReturn(Set.of());
                long count = service.getStats().getConnectionsPerMinute();
                long minuteAfter = System.currentTimeMillis() / 60000;
                if (minuteBefore == minuteAfter) {
                    assertTrue(count >= 1);
                    return;
                }
            }
        }
        throw new AssertionError("连续三次跨分钟边界，无法锁定计数");
    }

    @Test
    void 清理全部_超时阈值恒零且文案逐字() {
        try (MockedStatic<WebSocketSessionHolder> holder = mockStatic(WebSocketSessionHolder.class)) {
            holder.when(() -> WebSocketSessionHolder.cleanTimeoutSessions(0)).thenReturn(7);
            assertEquals("Cleanup completed, cleaned: 7", service.cleanup());
        }
    }

    @Test
    void 按用户清理_只关闭开放会话且计数只含关闭成功() throws IOException {
        WebSocketSession open = mock(WebSocketSession.class);
        when(open.isOpen()).thenReturn(true);
        WebSocketSession closed = mock(WebSocketSession.class);
        when(closed.isOpen()).thenReturn(false);
        try (MockedStatic<WebSocketSessionHolder> holder = mockStatic(WebSocketSessionHolder.class)) {
            holder.when(() -> WebSocketSessionHolder.getSessionMetadataForUser(9L))
                    .thenReturn(List.of(new SessionMetadata(open, "s1"), new SessionMetadata(closed, "s1")));

            assertEquals("Cleanup completed for user: 9, cleaned: 1", service.cleanupByUserId(9L));
            verify(open).close(CloseStatus.GOING_AWAY);
            verify(closed, never()).close(any(CloseStatus.class));
        }
    }

    @Test
    void 按用户清理_关闭异常跳过该会话继续处理其余() throws IOException {
        WebSocketSession bad = mock(WebSocketSession.class);
        when(bad.isOpen()).thenReturn(true);
        doThrow(new IOException("broken pipe")).when(bad).close(CloseStatus.GOING_AWAY);
        WebSocketSession good = mock(WebSocketSession.class);
        when(good.isOpen()).thenReturn(true);
        try (MockedStatic<WebSocketSessionHolder> holder = mockStatic(WebSocketSessionHolder.class)) {
            holder.when(() -> WebSocketSessionHolder.getSessionMetadataForUser(9L))
                    .thenReturn(List.of(new SessionMetadata(bad, "s1"), new SessionMetadata(good, "s1")));

            assertEquals("Cleanup completed for user: 9, cleaned: 1", service.cleanupByUserId(9L));
            verify(good).close(CloseStatus.GOING_AWAY);
        }
    }

    @Test
    void 按用户清理_无会话时文案计数为零() {
        try (MockedStatic<WebSocketSessionHolder> holder = mockStatic(WebSocketSessionHolder.class)) {
            holder.when(() -> WebSocketSessionHolder.getSessionMetadataForUser(9L)).thenReturn(List.of());
            assertEquals("Cleanup completed for user: 9, cleaned: 0", service.cleanupByUserId(9L));
        }
    }

    @Test
    void 清理空闲连接_秒数透传为int() {
        try (MockedStatic<WebSocketSessionHolder> holder = mockStatic(WebSocketSessionHolder.class)) {
            holder.when(() -> WebSocketSessionHolder.cleanTimeoutSessions(300)).thenReturn(4);
            assertEquals(4, service.cleanupIdleConnections(300L));
        }
    }

    @Test
    void 清理空闲连接_超int范围秒数按窄化截断存量口径() {
        try (MockedStatic<WebSocketSessionHolder> holder = mockStatic(WebSocketSessionHolder.class)) {
            // (int) 4294967297L == 1，锁住存量窄化转换语义
            holder.when(() -> WebSocketSessionHolder.cleanTimeoutSessions(1)).thenReturn(2);
            assertEquals(2, service.cleanupIdleConnections(4294967297L));
        }
    }

    @Test
    void 记录连接_静态入口不抛异常() {
        assertDoesNotThrow(MonitorWebSocketDomainServiceImpl::recordConnection);
    }
}