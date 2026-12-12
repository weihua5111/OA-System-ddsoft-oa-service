package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileUserRecord 聚合行为锁定测试（只锁现状，含 type 为 null 时 NPE 的拆箱 quirk）。
 */
@Tag("dev")
@Tag("local")
class FileUserRecordTest {

    @Test
    void 类型判定_三分支() {
        FileUserRecord r = new FileUserRecord();
        r.setType(1);
        assertTrue(r.isRecent());
        assertFalse(r.isCommon());
        assertFalse(r.isFavorite());
        r.setType(2);
        assertFalse(r.isRecent());
        assertTrue(r.isCommon());
        r.setType(3);
        assertTrue(r.isFavorite());
        r.setType(9);
        assertFalse(r.isRecent());
        assertFalse(r.isCommon());
        assertFalse(r.isFavorite());
    }

    @Test
    void 类型判定_type为null时抛NPE_现状锁定() {
        // 疑似缺陷：TYPE_RECENT == type 对 Integer 拆箱，type 未赋值即 NPE。只锁现状不修。
        FileUserRecord r = new FileUserRecord();
        assertThrows(NullPointerException.class, r::isRecent);
        assertThrows(NullPointerException.class, r::isCommon);
        assertThrows(NullPointerException.class, r::isFavorite);
    }

    @Test
    void builder与setter_字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileUserRecord r = FileUserRecord.builder()
                .id(1L).userId("u1").fileId(2L).fileName("a.txt").fileType("file")
                .type(FileUserRecord.TYPE_RECENT).accessCount(5)
                .createTime(t).updateTime(t.plusHours(1))
                .build();
        assertEquals(1L, r.getId());
        assertEquals("u1", r.getUserId());
        assertEquals(2L, r.getFileId());
        assertEquals("a.txt", r.getFileName());
        assertEquals("file", r.getFileType());
        assertEquals(1, r.getType());
        assertEquals(5, r.getAccessCount());
        assertEquals(t, r.getCreateTime());
        assertEquals(t.plusHours(1), r.getUpdateTime());
        r.setAccessCount(6);
        assertEquals(6, r.getAccessCount());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        FileUserRecord a = FileUserRecord.builder().id(1L).userId("u").type(1).build();
        FileUserRecord b = FileUserRecord.builder().id(1L).userId("u").type(1).build();
        FileUserRecord c = FileUserRecord.builder().id(1L).userId("u").type(2).build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("userId=u"));
    }

    @Test
    void 常量口径_最近使用阈值为3() {
        assertEquals(1, FileUserRecord.TYPE_RECENT);
        assertEquals(2, FileUserRecord.TYPE_COMMON);
        assertEquals(3, FileUserRecord.TYPE_FAVORITE);
        // 产品口径：每记三次才进最近使用，阈值固定 3
        assertEquals(3, FileUserRecord.RECENT_MIN_ACCESS);
    }
}