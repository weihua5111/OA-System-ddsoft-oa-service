package org.flowengine.filemanager.domain.service.filemanager.event;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileDeletedEvent 事件载荷锁定测试（record 不可变载体）。
 */
@Tag("dev")
@Tag("local")
class FileDeletedEventTest {

    @Test
    void 载荷字段集_六要素往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileDeletedEvent e = new FileDeletedEvent(1L, "a.txt", "/data/a.txt", "/profile/a.txt", "u1", t);
        assertEquals(1L, e.fileId());
        assertEquals("a.txt", e.fileName());
        assertEquals("/data/a.txt", e.filePath());
        assertEquals("/profile/a.txt", e.fileHref());
        assertEquals("u1", e.operatorId());
        assertEquals(t, e.occurredAt());
        assertInstanceOf(FileDomainEvent.class, e);
        // 载荷字段集固定为 6 个组件，增删组件会破坏消费方
        assertEquals(6, FileDeletedEvent.class.getRecordComponents().length);
    }

    @Test
    void record相等性_按全组件() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileDeletedEvent a = new FileDeletedEvent(1L, "a", "/p", "/h", "u", t);
        FileDeletedEvent b = new FileDeletedEvent(1L, "a", "/p", "/h", "u", t);
        FileDeletedEvent c = new FileDeletedEvent(1L, "a", "/p", "/h2", "u", t);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("filePath=/p"));
    }

    @Test
    void 允许null组件_不做校验_现状锁定() {
        FileDeletedEvent e = new FileDeletedEvent(null, null, null, null, null, null);
        assertNull(e.fileId());
        assertNull(e.occurredAt());
    }
}