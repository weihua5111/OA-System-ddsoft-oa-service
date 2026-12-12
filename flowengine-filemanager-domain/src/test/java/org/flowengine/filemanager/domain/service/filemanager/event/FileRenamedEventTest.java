package org.flowengine.filemanager.domain.service.filemanager.event;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileRenamedEvent 事件载荷锁定测试。
 */
@Tag("dev")
@Tag("local")
class FileRenamedEventTest {

    @Test
    void 载荷字段集_五要素往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileRenamedEvent e = new FileRenamedEvent(1L, "old.txt", "new.txt", "u1", t);
        assertEquals(1L, e.fileId());
        assertEquals("old.txt", e.oldName());
        assertEquals("new.txt", e.newName());
        assertEquals("u1", e.operatorId());
        assertEquals(t, e.occurredAt());
        assertInstanceOf(FileDomainEvent.class, e);
        // 现状：本事件用 oldName/newName，无 fileName 组件
        assertEquals(5, FileRenamedEvent.class.getRecordComponents().length);
    }

    @Test
    void record相等性_按全组件() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileRenamedEvent a = new FileRenamedEvent(1L, "o", "n", "u", t);
        FileRenamedEvent b = new FileRenamedEvent(1L, "o", "n", "u", t);
        FileRenamedEvent c = new FileRenamedEvent(1L, "o", "n2", "u", t);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("oldName=o"));
    }

    @Test
    void 允许null组件_不做校验_现状锁定() {
        FileRenamedEvent e = new FileRenamedEvent(null, null, null, null, null);
        assertNull(e.oldName());
        assertNull(e.newName());
    }
}