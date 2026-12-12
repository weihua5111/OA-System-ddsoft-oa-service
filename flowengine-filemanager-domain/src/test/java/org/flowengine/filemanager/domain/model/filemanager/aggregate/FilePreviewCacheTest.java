package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FilePreviewCache 纯数据聚合行为锁定测试。
 */
@Tag("dev")
@Tag("local")
class FilePreviewCacheTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FilePreviewCache c = FilePreviewCache.builder()
                .id(1L).fileId(2L).sourceSuffix("docx").cachePath("/cache/a.pdf")
                .pageRange("1-10").sourceHash("h1").hitCount(5).createTime(t)
                .build();
        assertEquals(1L, c.getId());
        assertEquals(2L, c.getFileId());
        assertEquals("docx", c.getSourceSuffix());
        assertEquals("/cache/a.pdf", c.getCachePath());
        assertEquals("1-10", c.getPageRange());
        assertEquals("h1", c.getSourceHash());
        assertEquals(5, c.getHitCount());
        assertEquals(t, c.getCreateTime());
        c.setHitCount(6);
        assertEquals(6, c.getHitCount());
    }

    @Test
    void 无参构造器_默认值全null() {
        FilePreviewCache c = new FilePreviewCache();
        assertNull(c.getId());
        assertNull(c.getHitCount());
        assertNull(c.getCachePath());
        assertNull(c.getCreateTime());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        FilePreviewCache a = FilePreviewCache.builder().id(1L).sourceHash("h").build();
        FilePreviewCache b = FilePreviewCache.builder().id(1L).sourceHash("h").build();
        FilePreviewCache c = FilePreviewCache.builder().id(1L).sourceHash("x").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("sourceHash=h"));
    }
}