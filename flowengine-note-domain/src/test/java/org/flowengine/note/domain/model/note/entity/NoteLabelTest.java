package org.flowengine.note.domain.model.note.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 标签实体单元测试。
 * 锁定名称校验顺序与文案（空白先于超长）、创建类型缺省、归属守卫。
 */
@Tag("dev")
@Tag("local")
class NoteLabelTest {

    @Test
    void 名称校验_null与空白拒绝文案() {
        assertEquals("Label name cannot be blank", assertThrows(IllegalArgumentException.class,
                () -> NoteLabel.validateName(null)).getMessage());
        assertEquals("Label name cannot be blank", assertThrows(IllegalArgumentException.class,
                () -> NoteLabel.validateName("")).getMessage());
        assertEquals("Label name cannot be blank", assertThrows(IllegalArgumentException.class,
                () -> NoteLabel.validateName("   ")).getMessage());
    }

    @Test
    void 名称校验_超100拒绝文案() {
        assertEquals("Label name cannot exceed 100 characters", assertThrows(IllegalArgumentException.class,
                () -> NoteLabel.validateName("A".repeat(101))).getMessage());
    }

    @Test
    void 名称校验_空白且超长先报空白() {
        assertEquals("Label name cannot be blank", assertThrows(IllegalArgumentException.class,
                () -> NoteLabel.validateName(" ".repeat(101))).getMessage());
    }

    @Test
    void 名称校验_恰100通过() {
        assertDoesNotThrow(() -> NoteLabel.validateName("A".repeat(100)));
    }

    @Test
    void 创建缺省_类型null落私有() {
        NoteLabel label = new NoteLabel();
        label.initForCreate(1L, "名", null);
        assertEquals(1L, label.getUserId());
        assertEquals("名", label.getNoteLabel());
        assertEquals("0", label.getNoteLabelType());
        assertNotNull(label.getCreateTime());
    }

    @Test
    void 创建缺省_显式类型原样保留无白名单() {
        NoteLabel label = new NoteLabel();
        label.initForCreate(1L, "名", "9");
        assertEquals("9", label.getNoteLabelType());
    }

    @Test
    void 归属守卫_非创建人抛传入文案() {
        NoteLabel label = new NoteLabel();
        label.setUserId(1L);
        SecurityException ex = assertThrows(SecurityException.class,
                () -> label.requireOwnedBy(2L, "无权删除他人标签"));
        assertEquals("无权删除他人标签", ex.getMessage());
    }

    @Test
    void 归属守卫_创建人为null同样拒绝() {
        NoteLabel label = new NoteLabel();
        SecurityException ex = assertThrows(SecurityException.class,
                () -> label.requireOwnedBy(1L, "无权删除他人标签"));
        assertEquals("无权删除他人标签", ex.getMessage());
    }

    @Test
    void 归属守卫_创建人通过() {
        NoteLabel label = new NoteLabel();
        label.setUserId(1L);
        assertDoesNotThrow(() -> label.requireOwnedBy(1L, "任意文案"));
    }
}