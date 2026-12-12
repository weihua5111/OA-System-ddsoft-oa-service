package org.flowengine.filemanager.domain.service.filemanager.event;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileRecycledEvent 事件载荷锁定测试。
 */
@Tag("dev")
@Tag("local")
class FileRecycledEventTest {

    @Test
    void 载荷字段集_四要素往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileRecycledEvent e = new FileRecycledEvent(1L, "a.txt", "u1", t);
        assertEquals(1L, e.fileId());
        assertEquals("a.txt", e.fileName());
        assertEquals("u1", e.operatorId());
        assertEquals(t, e.occurredAt());
        assertInstanceOf(FileDomainEvent.class, e);
        assertEquals(4, FileRecycledEvent.class.getRecordComponents().length);
    }

    @Test
    void record相等性_按全组件() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileRecycledEvent a = new FileRecycledEvent(1L, "a", "u", t);
        FileRecycledEvent b = new FileRecycledEvent(1L, "a", "u", t);
        FileRecycledEvent c = new FileRecycledEvent(2L, "a", "u", t);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("fileName=a"));
    }

    @Test
    void 允许null组件_不做校验_现状锁定() {
        FileRecycledEvent e = new FileRecycledEvent(null, null, null, null);
        assertNull(e.fileId());
        assertNull(e.operatorId());
    }
}