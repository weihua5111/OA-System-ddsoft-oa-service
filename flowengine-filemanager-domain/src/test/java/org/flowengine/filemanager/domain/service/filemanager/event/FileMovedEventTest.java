package org.flowengine.filemanager.domain.service.filemanager.event;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileMovedEvent 事件载荷锁定测试。
 */
@Tag("dev")
@Tag("local")
class FileMovedEventTest {

    @Test
    void 载荷字段集_六要素往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileMovedEvent e = new FileMovedEvent(1L, "a.txt", 2L, 3L, "u1", t);
        assertEquals(1L, e.fileId());
        assertEquals("a.txt", e.fileName());
        assertEquals(2L, e.sourceParentId());
        assertEquals(3L, e.targetParentId());
        assertEquals("u1", e.operatorId());
        assertEquals(t, e.occurredAt());
        assertInstanceOf(FileDomainEvent.class, e);
        assertEquals(6, FileMovedEvent.class.getRecordComponents().length);
    }

    @Test
    void 根目录语义_父目录ID允许null() {
        // 契约：根目录的 source/targetParentId 为 null
        FileMovedEvent e = new FileMovedEvent(1L, "a", null, null, "u", null);
        assertNull(e.sourceParentId());
        assertNull(e.targetParentId());
    }

    @Test
    void record相等性_按全组件() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileMovedEvent a = new FileMovedEvent(1L, "a", 2L, 3L, "u", t);
        FileMovedEvent b = new FileMovedEvent(1L, "a", 2L, 3L, "u", t);
        FileMovedEvent c = new FileMovedEvent(1L, "a", 2L, 4L, "u", t);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("targetParentId=3"));
    }
}