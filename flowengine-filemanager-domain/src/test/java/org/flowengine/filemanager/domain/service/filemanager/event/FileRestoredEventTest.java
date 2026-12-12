package org.flowengine.filemanager.domain.service.filemanager.event;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileRestoredEvent 事件载荷锁定测试。
 */
@Tag("dev")
@Tag("local")
class FileRestoredEventTest {

    @Test
    void 载荷字段集_四要素往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileRestoredEvent e = new FileRestoredEvent(1L, "a.txt", "u1", t);
        assertEquals(1L, e.fileId());
        assertEquals("a.txt", e.fileName());
        assertEquals("u1", e.operatorId());
        assertEquals(t, e.occurredAt());
        assertInstanceOf(FileDomainEvent.class, e);
        assertEquals(4, FileRestoredEvent.class.getRecordComponents().length);
    }

    @Test
    void record相等性_按全组件() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileRestoredEvent a = new FileRestoredEvent(1L, "a", "u", t);
        FileRestoredEvent b = new FileRestoredEvent(1L, "a", "u", t);
        FileRestoredEvent c = new FileRestoredEvent(1L, "b", "u", t);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("operatorId=u"));
    }

    @Test
    void 允许null组件_不做校验_现状锁定() {
        FileRestoredEvent e = new FileRestoredEvent(null, null, null, null);
        assertNull(e.fileId());
        assertNull(e.fileName());
    }
}