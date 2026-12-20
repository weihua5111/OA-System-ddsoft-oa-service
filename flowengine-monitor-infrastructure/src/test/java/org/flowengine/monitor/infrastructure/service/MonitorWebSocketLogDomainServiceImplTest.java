package org.flowengine.monitor.infrastructure.service;

import org.flowengine.monitor.domain.model.aggregate.MonitorWebSocketLog;
import org.flowengine.monitor.domain.vo.WebSocketLogStatsVO;
import org.flowengine.monitor.infrastructure.persistence.mapper.MonitorWebSocketLogMapper;
import org.flowengine.monitor.infrastructure.persistence.po.MonitorWebSocketLogPO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Calendar;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * WebSocket日志领域服务行为锁定测试。
 * 锁定：连接落库缺省（ONLINE+当前时间）、断开时长按秒截断、
 * 落库失败静默吞掉（监控旁路不影响主链路）、分页偏移口径、今日零点口径。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class MonitorWebSocketLogDomainServiceImplTest {

    @Mock
    private MonitorWebSocketLogMapper webSocketLogMapper;

    @InjectMocks
    private MonitorWebSocketLogDomainServiceImpl service;

    @Test
    void 记录连接_全字段映射且状态ONLINE连接时间取当前() {
        long before = System.currentTimeMillis();
        service.recordConnection("s1", 9L, "张三", "研发部", "1.2.3.4", "本地",
                "Chrome", "Windows", "web", "web-key", "NOTIFICATION", "t1");
        long after = System.currentTimeMillis();

        // M4 monitor 批：insert 已改挂 PO（列集与填充策略逐字承接），捕获对象换成 PO，断言字段值逐字不动
        ArgumentCaptor<MonitorWebSocketLogPO> captor = ArgumentCaptor.forClass(MonitorWebSocketLogPO.class);
        verify(webSocketLogMapper).insert(captor.capture());
        MonitorWebSocketLogPO saved = captor.getValue();
        assertEquals("s1", saved.getSessionId());
        assertEquals(9L, saved.getUserId());
        assertEquals("张三", saved.getUserName());
        assertEquals("研发部", saved.getDeptName());
        assertEquals("1.2.3.4", saved.getIpAddress());
        assertEquals("本地", saved.getLocation());
        assertEquals("Chrome", saved.getBrowser());
        assertEquals("Windows", saved.getOs());
        assertEquals("web", saved.getDeviceType());
        assertEquals("web-key", saved.getClientKey());
        assertEquals("NOTIFICATION", saved.getConnectionType());
        assertEquals("t1", saved.getTenantId());
        assertEquals("ONLINE", saved.getStatus());
        assertTrue(saved.getConnectTime().getTime() >= before);
        assertTrue(saved.getConnectTime().getTime() <= after);
    }

    @Test
    void 记录连接_落库异常静默吞掉不上抛() {
        doThrow(new RuntimeException("db down")).when(webSocketLogMapper).insert(any(MonitorWebSocketLogPO.class));
        assertDoesNotThrow(() -> service.recordConnection("s1", 9L, "张三", "研发部", "1.2.3.4", "本地",
                "Chrome", "Windows", "web", "web-key", "NOTIFICATION", "t1"));
    }

    @Test
    void 记录断开_时长按秒截断且断开时间与更新时间同一时刻() {
        Date connectTime = new Date(System.currentTimeMillis() - 1500);
        MonitorWebSocketLog online = new MonitorWebSocketLog();
        online.setConnectTime(connectTime);
        when(webSocketLogMapper.selectBySessionIdOnline("s1")).thenReturn(online);

        service.recordDisconnect("s1", "CLOSED");

        ArgumentCaptor<Date> disconnectCaptor = ArgumentCaptor.forClass(Date.class);
        ArgumentCaptor<Long> durationCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<Date> updateCaptor = ArgumentCaptor.forClass(Date.class);
        verify(webSocketLogMapper).updateDisconnectInfo(eq("s1"), disconnectCaptor.capture(),
                durationCaptor.capture(), eq("CLOSED"), eq("OFFLINE"), updateCaptor.capture());
        Date now = disconnectCaptor.getValue();
        assertSame(now, updateCaptor.getValue());
        assertEquals((now.getTime() - connectTime.getTime()) / 1000, durationCaptor.getValue());
    }

    @Test
    void 记录断开_无在线记录不更新() {
        when(webSocketLogMapper.selectBySessionIdOnline("s1")).thenReturn(null);
        service.recordDisconnect("s1", "CLOSED");
        verify(webSocketLogMapper, never()).updateDisconnectInfo(anyString(), any(), anyLong(), anyString(), anyString(), any());
    }

    @Test
    void 记录断开_查询异常静默吞掉() {
        when(webSocketLogMapper.selectBySessionIdOnline("s1")).thenThrow(new RuntimeException("db down"));
        assertDoesNotThrow(() -> service.recordDisconnect("s1", "CLOSED"));
    }

    @Test
    void 记录断开_更新异常静默吞掉() {
        MonitorWebSocketLog online = new MonitorWebSocketLog();
        online.setConnectTime(new Date());
        when(webSocketLogMapper.selectBySessionIdOnline("s1")).thenReturn(online);
        when(webSocketLogMapper.updateDisconnectInfo(anyString(), any(), anyLong(), anyString(), anyString(), any()))
                .thenThrow(new RuntimeException("db down"));
        assertDoesNotThrow(() -> service.recordDisconnect("s1", "CLOSED"));
    }

    @Test
    void 标记会话过期_断开原因固定EXPIRED() {
        MonitorWebSocketLog online = new MonitorWebSocketLog();
        online.setConnectTime(new Date());
        when(webSocketLogMapper.selectBySessionIdOnline("s1")).thenReturn(online);

        service.markSessionExpired("s1");

        verify(webSocketLogMapper).updateDisconnectInfo(eq("s1"), any(), anyLong(), eq("EXPIRED"), eq("OFFLINE"), any());
    }

    @Test
    void 清理过期日志_返回删除条数() {
        Date before = new Date();
        when(webSocketLogMapper.deleteOldLogs(before)).thenReturn(7);
        assertEquals(7, service.cleanExpiredLogs(before));
    }

    @Test
    void 清理过期日志_异常时返回零不上抛() {
        Date before = new Date();
        when(webSocketLogMapper.deleteOldLogs(before)).thenThrow(new RuntimeException("db down"));
        assertEquals(0, service.cleanExpiredLogs(before));
    }

    @Test
    void 分页查询_偏移量为页码减一乘页大小() {
        List<MonitorWebSocketLog> rows = List.of(new MonitorWebSocketLog());
        when(webSocketLogMapper.selectLogsForPage(40, 20, "u", "ip")).thenReturn(rows);
        assertSame(rows, service.queryLogs(3, 20, "u", "ip"));
    }

    @Test
    void 分页查询_首页偏移量为零() {
        service.queryLogs(1, 20, null, null);
        verify(webSocketLogMapper).selectLogsForPage(0, 20, null, null);
    }

    @Test
    void 用户连接历史_透传仓储() {
        List<MonitorWebSocketLog> rows = List.of(new MonitorWebSocketLog());
        when(webSocketLogMapper.selectByUserId(9L, 50)).thenReturn(rows);
        assertSame(rows, service.getUserConnectionHistory(9L, 50));
    }

    // 20261219-chenweihua：分页/历史条数上限（§3.1 分页必须带上限）
    @Test
    void 分页查询_页大小超上限按上限截断() {
        service.queryLogs(1, 100000, null, null);
        verify(webSocketLogMapper).selectLogsForPage(0, MonitorWebSocketLogDomainServiceImpl.MAX_PAGE_SIZE, null, null);
    }

    @Test
    void 分页查询_页大小小于一按一处理() {
        service.queryLogs(1, 0, null, null);
        verify(webSocketLogMapper).selectLogsForPage(0, 1, null, null);
    }

    @Test
    void 分页查询_页码小于一按首页处理不产生负偏移() {
        service.queryLogs(0, 20, null, null);
        verify(webSocketLogMapper).selectLogsForPage(0, 20, null, null);
    }

    @Test
    void 分页查询_超大页码偏移量不溢出为负数() {
        service.queryLogs(Integer.MAX_VALUE, MonitorWebSocketLogDomainServiceImpl.MAX_PAGE_SIZE, null, null);
        verify(webSocketLogMapper).selectLogsForPage(Integer.MAX_VALUE,
                MonitorWebSocketLogDomainServiceImpl.MAX_PAGE_SIZE, null, null);
    }

    @Test
    void 用户连接历史_条数超上限按上限截断() {
        service.getUserConnectionHistory(9L, 100000);
        verify(webSocketLogMapper).selectByUserId(9L, MonitorWebSocketLogDomainServiceImpl.MAX_HISTORY_LIMIT);
    }

    @Test
    void 用户连接历史_条数小于一按一处理() {
        service.getUserConnectionHistory(9L, 0);
        verify(webSocketLogMapper).selectByUserId(9L, 1);
    }

    @Test
    void 统计连接数_透传仓储() {
        Date start = new Date(1000);
        Date end = new Date(2000);
        when(webSocketLogMapper.countLogs("u", "ip", start, end)).thenReturn(5L);
        assertEquals(5L, service.countLogs("u", "ip", start, end));
    }

    @Test
    void 统计装配_六项计数各归其位且今日口径取本地零点() {
        when(webSocketLogMapper.countOnlineConnections()).thenReturn(11L);
        when(webSocketLogMapper.countOnlineUsers()).thenReturn(12L);
        when(webSocketLogMapper.countOnlineIps()).thenReturn(13L);
        when(webSocketLogMapper.countTodayTotalConnections(any())).thenReturn(21L);
        when(webSocketLogMapper.countTodayOnlineUsers(any())).thenReturn(22L);
        when(webSocketLogMapper.countTodayDisconnections(any())).thenReturn(23L);

        WebSocketLogStatsVO stats = service.getStats();

        assertEquals(11L, stats.getOnlineCount());
        assertEquals(12L, stats.getOnlineUserCount());
        assertEquals(13L, stats.getOnlineIpCount());
        assertEquals(21L, stats.getTodayTotalCount());
        assertEquals(22L, stats.getTodayOnlineUserCount());
        assertEquals(23L, stats.getTodayDisconnectCount());

        ArgumentCaptor<Date> todayCaptor = ArgumentCaptor.forClass(Date.class);
        verify(webSocketLogMapper).countTodayTotalConnections(todayCaptor.capture());
        ArgumentCaptor<Date> userCaptor = ArgumentCaptor.forClass(Date.class);
        verify(webSocketLogMapper).countTodayOnlineUsers(userCaptor.capture());
        ArgumentCaptor<Date> disconnectCaptor = ArgumentCaptor.forClass(Date.class);
        verify(webSocketLogMapper).countTodayDisconnections(disconnectCaptor.capture());
        Date todayStart = todayCaptor.getValue();
        assertSame(todayStart, userCaptor.getValue());
        assertSame(todayStart, disconnectCaptor.getValue());
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(todayStart);
        assertEquals(0, calendar.get(Calendar.HOUR_OF_DAY));
        assertEquals(0, calendar.get(Calendar.MINUTE));
        assertEquals(0, calendar.get(Calendar.SECOND));
        assertEquals(0, calendar.get(Calendar.MILLISECOND));
        long now = System.currentTimeMillis();
        assertTrue(todayStart.getTime() <= now);
        assertTrue(now - todayStart.getTime() < 24L * 3600 * 1000);
    }
}