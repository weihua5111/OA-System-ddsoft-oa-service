package org.flowengine.note.domain.model.note.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 授权实体单元测试。
 * 锁定创建缺省：授权类型恒为授予（0），accType 原样透传不做白名单。
 */
@Tag("dev")
@Tag("local")
class NoteAuthTest {

    @Test
    void 创建缺省_授权类型恒为授予() {
        NoteAuth auth = new NoteAuth();
        auth.initForCreate(9L, 2L, "1", 1L);
        assertEquals("0", auth.getAuthType());
        assertNotNull(auth.getCreateTime());
    }

    @Test
    void 创建缺省_字段全透传() {
        NoteAuth auth = new NoteAuth();
        auth.initForCreate(9L, 2L, "1", 1L);
        assertEquals(9L, auth.getNoteId());
        assertEquals(2L, auth.getAccUserId());
        assertEquals("1", auth.getAccType());
        assertEquals(1L, auth.getAuthUserId());
    }

    @Test
    void 创建缺省_accType为null原样保留() {
        NoteAuth auth = new NoteAuth();
        auth.initForCreate(9L, 2L, null, 1L);
        assertNull(auth.getAccType());
    }
}