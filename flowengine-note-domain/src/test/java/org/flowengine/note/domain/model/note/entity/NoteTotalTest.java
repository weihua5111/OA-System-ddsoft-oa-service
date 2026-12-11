package org.flowengine.note.domain.model.note.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 便签聚合根单元测试。
 * 锁定归属判定（null 口径）、删除态判定、创建缺省、更新 null 覆盖与审计、标签标记。
 */
@Tag("dev")
@Tag("local")
class NoteTotalTest {

    private NoteTotal note(Long ownerId) {
        NoteTotal n = new NoteTotal();
        n.setUserId(ownerId);
        return n;
    }

    @Test
    void 归属判定_创建人本人为真() {
        assertTrue(note(1L).isOwnedBy(1L));
    }

    @Test
    void 归属判定_他人为假() {
        assertFalse(note(1L).isOwnedBy(2L));
    }

    @Test
    void 归属判定_入参null为假() {
        assertFalse(note(1L).isOwnedBy(null));
    }

    @Test
    void 归属判定_创建人为null为假() {
        assertFalse(note(null).isOwnedBy(1L));
        assertFalse(note(null).isOwnedBy(null));
    }

    @Test
    void 归属守卫_非创建人抛传入文案() {
        SecurityException ex = assertThrows(SecurityException.class,
                () -> note(1L).requireOwnedBy(2L, "无权修改他人便签"));
        assertEquals("无权修改他人便签", ex.getMessage());
    }

    @Test
    void 归属守卫_创建人为null同样拒绝() {
        SecurityException ex = assertThrows(SecurityException.class,
                () -> note(null).requireOwnedBy(1L, "无权删除他人便签"));
        assertEquals("无权删除他人便签", ex.getMessage());
    }

    @Test
    void 归属守卫_创建人通过() {
        assertDoesNotThrow(() -> note(1L).requireOwnedBy(1L, "任意文案"));
    }

    @Test
    void 删除态_null与0为未删除() {
        NoteTotal n = new NoteTotal();
        assertFalse(n.isDeleted());
        n.setDelFlag(0);
        assertFalse(n.isDeleted());
    }

    @Test
    void 删除态_仅1为已删除其他值不算() {
        NoteTotal n = new NoteTotal();
        n.setDelFlag(1);
        assertTrue(n.isDeleted());
        n.setDelFlag(2);
        assertFalse(n.isDeleted());
    }

    @Test
    void 创建缺省_私有类型未删除并记录双时间() {
        NoteTotal n = new NoteTotal();
        n.initForCreate(1L, "标题", "内容", "目录");
        assertEquals(1L, n.getUserId());
        assertEquals("标题", n.getNoteTitle());
        assertEquals("内容", n.getNoteContent());
        assertEquals("目录", n.getNoteDirectory());
        assertEquals("0", n.getNoteLabelType());
        assertEquals(0, n.getDelFlag());
        assertNotNull(n.getCreateTime());
        assertNotNull(n.getUpdateTime());
    }

    @Test
    void 创建缺省_不触碰标签父级排序分享字段() {
        NoteTotal n = new NoteTotal();
        n.initForCreate(1L, "t", "c", "d");
        assertNull(n.getNoteLabel());
        assertNull(n.getNoteParentId());
        assertNull(n.getNoteSort());
        assertNull(n.getNoteShareUser());
        assertNull(n.getCreateBy());
        assertNull(n.getUpdateBy());
    }

    @Test
    void 更新_覆盖三字段并记录更新人与时间() {
        NoteTotal n = note(1L);
        n.setNoteTitle("旧");
        n.setNoteContent("旧容");
        n.setNoteDirectory("旧目");
        n.applyUpdate("新", "新容", "新目", 1L);
        assertEquals("新", n.getNoteTitle());
        assertEquals("新容", n.getNoteContent());
        assertEquals("新目", n.getNoteDirectory());
        assertEquals(1L, n.getUpdateBy());
        assertNotNull(n.getUpdateTime());
    }

    @Test
    void 更新_null入参同样覆盖旧值() {
        NoteTotal n = note(1L);
        n.setNoteTitle("旧");
        n.setNoteContent("旧容");
        n.setNoteDirectory("旧目");
        n.applyUpdate(null, null, null, 1L);
        assertNull(n.getNoteTitle());
        assertNull(n.getNoteContent());
        assertNull(n.getNoteDirectory());
    }

    @Test
    void 更新_不改创建时间与归属() {
        NoteTotal n = note(1L);
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 0, 0);
        n.setCreateTime(created);
        n.applyUpdate("新", null, null, 2L);
        assertEquals(created, n.getCreateTime());
        assertEquals(1L, n.getUserId());
        assertEquals(2L, n.getUpdateBy());
    }

    @Test
    void 标签判定与标记_未知类型两判定皆假() {
        NoteTotal n = new NoteTotal();
        assertFalse(n.isPrivateLabel());
        assertFalse(n.isPublicLabel());
        n.markPublic();
        assertTrue(n.isPublicLabel());
        assertFalse(n.isPrivateLabel());
        n.markPrivate();
        assertTrue(n.isPrivateLabel());
        assertFalse(n.isPublicLabel());
        n.setNoteLabelType("9");
        assertFalse(n.isPrivateLabel());
        assertFalse(n.isPublicLabel());
    }
}