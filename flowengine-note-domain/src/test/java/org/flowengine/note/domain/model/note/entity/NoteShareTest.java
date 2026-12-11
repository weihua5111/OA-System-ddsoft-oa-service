package org.flowengine.note.domain.model.note.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 分享实体单元测试。
 * 锁定创建缺省（只读/用户类型/浏览数 0）、令牌形态、五档权限谓词口径、浏览数 null 起点。
 */
@Tag("dev")
@Tag("local")
class NoteShareTest {

    @Test
    void 创建缺省_权限只读对象类型用户() {
        NoteShare share = new NoteShare();
        share.initForCreate(9L, "3", null, null);
        assertEquals(9L, share.getNoteId());
        assertEquals("3", share.getNoteSharePeople());
        assertEquals("0", share.getNoteShareAuth());
        assertEquals("0", share.getNoteShareObjType());
        assertEquals(0, share.getViewCount());
        assertNotNull(share.getCreateTime());
    }

    @Test
    void 创建缺省_显式权限与对象类型原样保留() {
        NoteShare share = new NoteShare();
        share.initForCreate(9L, "3", "9", "8");
        assertEquals("9", share.getNoteShareAuth());
        assertEquals("8", share.getNoteShareObjType());
    }

    @Test
    void 创建缺省_令牌32位十六进制无连字符() {
        NoteShare share = new NoteShare();
        share.initForCreate(9L, "3", null, null);
        assertTrue(share.getShareToken().matches("[0-9a-f]{32}"));
    }

    @Test
    void 令牌生成_两次不同() {
        assertNotEquals(NoteShare.newShareToken(), NoteShare.newShareToken());
    }

    @Test
    void 读权限_五档全真() {
        for (String auth : new String[]{"0", "1", "2", "3", "4"}) {
            NoteShare share = new NoteShare();
            share.setNoteShareAuth(auth);
            assertTrue(share.hasReadPermission(), "auth=" + auth);
        }
    }

    @Test
    void 读权限_未知码与null为假() {
        NoteShare share = new NoteShare();
        assertFalse(share.hasReadPermission());
        share.setNoteShareAuth("9");
        assertFalse(share.hasReadPermission());
    }

    @Test
    void 写权限_仅写与创建者() {
        for (String auth : new String[]{"0", "1", "2", "3", "4", "9"}) {
            NoteShare share = new NoteShare();
            share.setNoteShareAuth(auth);
            assertEquals("1".equals(auth) || "4".equals(auth), share.hasWritePermission(), "auth=" + auth);
        }
    }

    @Test
    void 分享权限_仅分享与创建者() {
        for (String auth : new String[]{"0", "1", "2", "3", "4", "9"}) {
            NoteShare share = new NoteShare();
            share.setNoteShareAuth(auth);
            assertEquals("2".equals(auth) || "4".equals(auth), share.hasSharePermission(), "auth=" + auth);
        }
    }

    @Test
    void 下载权限_仅下载与创建者() {
        for (String auth : new String[]{"0", "1", "2", "3", "4", "9"}) {
            NoteShare share = new NoteShare();
            share.setNoteShareAuth(auth);
            assertEquals("3".equals(auth) || "4".equals(auth), share.hasDownloadPermission(), "auth=" + auth);
        }
    }

    @Test
    void 创建者判定_仅4() {
        for (String auth : new String[]{"0", "1", "2", "3", "4", "9"}) {
            NoteShare share = new NoteShare();
            share.setNoteShareAuth(auth);
            assertEquals("4".equals(auth), share.isCreator(), "auth=" + auth);
        }
    }

    @Test
    void 浏览数自增_null从0起() {
        NoteShare share = new NoteShare();
        share.incrementViewCount();
        assertEquals(1, share.getViewCount());
    }

    @Test
    void 浏览数自增_累加() {
        NoteShare share = new NoteShare();
        share.setViewCount(5);
        share.incrementViewCount();
        assertEquals(6, share.getViewCount());
    }
}