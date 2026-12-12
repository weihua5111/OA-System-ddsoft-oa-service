package org.flowengine.monitor.domain.model.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * WebSocket连接日志实体单元测试。
 * 锁定：上线缺省（ONLINE+当前时间、无条件覆盖旧值）、
 * 在线时长按秒截断（负值/NPE 属存量语义锁住不修）。
 */
@Tag("dev")
@Tag("local")
class MonitorWebSocketLogTest {

    @Test
    void 上线缺省_状态ONLINE且连接时间取当前() {
        MonitorWebSocketLog wsLog = new MonitorWebSocketLog();
        long before = System.currentTimeMillis();
        wsLog.markConnected();
        long after = System.currentTimeMillis();
        assertEquals("ONLINE", wsLog.getStatus());
        assertTrue(wsLog.getConnectTime().getTime() >= before);
        assertTrue(wsLog.getConnectTime().getTime() <= after);
    }

    @Test
    void 上线缺省_无条件覆盖旧连接时间与旧状态() {
        MonitorWebSocketLog wsLog = new MonitorWebSocketLog();
        wsLog.setConnectTime(new Date(0));
        wsLog.setStatus("OFFLINE");
        wsLog.markConnected();
        assertEquals("ONLINE", wsLog.getStatus());
        assertTrue(wsLog.getConnectTime().getTime() > 0);
    }

    @Test
    void 在线时长_整秒精确() {
        MonitorWebSocketLog wsLog = new MonitorWebSocketLog();
        wsLog.setConnectTime(new Date(10_000));
        assertEquals(60L, wsLog.durationSecondsAt(new Date(70_000)));
    }

    @Test
    void 在线时长_不足一秒截断为零() {
        MonitorWebSocketLog wsLog = new MonitorWebSocketLog();
        wsLog.setConnectTime(new Date(10_000));
        assertEquals(0L, wsLog.durationSecondsAt(new Date(10_999)));
    }

    @Test
    void 在线时长_毫秒余数向下截断() {
        MonitorWebSocketLog wsLog = new MonitorWebSocketLog();
        wsLog.setConnectTime(new Date(10_000));
        assertEquals(1L, wsLog.durationSecondsAt(new Date(11_500)));
    }

    @Test
    void 在线时长_同一时刻为零() {
        MonitorWebSocketLog wsLog = new MonitorWebSocketLog();
        Date now = new Date(10_000);
        wsLog.setConnectTime(now);
        assertEquals(0L, wsLog.durationSecondsAt(now));
    }

    @Test
    void 在线时长_断开早于连接为负值存量语义() {
        MonitorWebSocketLog wsLog = new MonitorWebSocketLog();
        wsLog.setConnectTime(new Date(70_000));
        assertEquals(-60L, wsLog.durationSecondsAt(new Date(10_000)));
    }

    @Test
    void 在线时长_连接时间缺失NPE存量语义() {
        MonitorWebSocketLog wsLog = new MonitorWebSocketLog();
        assertThrows(NullPointerException.class, () -> wsLog.durationSecondsAt(new Date()));
    }

    @Test
    void 在线时长_断开时间入参为null时NPE存量语义() {
        MonitorWebSocketLog wsLog = new MonitorWebSocketLog();
        wsLog.setConnectTime(new Date());
        assertThrows(NullPointerException.class, () -> wsLog.durationSecondsAt(null));
    }
}