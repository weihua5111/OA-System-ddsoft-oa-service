package org.flowengine.filemanager.domain.service.filemanager.event;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileDomainEvent 密封接口契约锁定测试。
 */
@Tag("dev")
@Tag("local")
class FileDomainEventTest {

    @Test
    void 密封许可清单_恰好五个事件() {
        assertTrue(FileDomainEvent.class.isSealed());
        Set<Class<?>> permits = new HashSet<>(Arrays.asList(FileDomainEvent.class.getPermittedSubclasses()));
        assertEquals(Set.of(FileDeletedEvent.class, FileRecycledEvent.class, FileRestoredEvent.class,
                FileMovedEvent.class, FileRenamedEvent.class), permits);
    }

    @Test
    void 接口视图_三要素访问器对所有实现一致() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileDomainEvent[] events = {
                new FileDeletedEvent(1L, "a", "/p", "/h", "u1", t),
                new FileRecycledEvent(1L, "a", "u1", t),
                new FileRestoredEvent(1L, "a", "u1", t),
                new FileMovedEvent(1L, "a", 2L, 3L, "u1", t),
                new FileRenamedEvent(1L, "old", "new", "u1", t)
        };
        for (FileDomainEvent e : events) {
            assertEquals(1L, e.fileId());
            assertEquals("u1", e.operatorId());
            assertEquals(t, e.occurredAt());
        }
    }

    @Test
    void 事件不依赖Spring_纯POJO契约() {
        // 口径：领域事件不继承 ApplicationEvent，保持领域层零 Spring 依赖
        assertEquals(Record.class, FileDeletedEvent.class.getSuperclass());
        assertTrue(FileDomainEvent.class.isInterface());
    }
}