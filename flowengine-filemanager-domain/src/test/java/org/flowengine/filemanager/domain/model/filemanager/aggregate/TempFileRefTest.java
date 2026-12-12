package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TempFileRef 纯数据聚合行为锁定测试（@Data，仅 id 与两种路径）。
 */
@Tag("dev")
@Tag("local")
class TempFileRefTest {

    @Test
    void setter与getter_全字段往返() {
        TempFileRef r = new TempFileRef();
        r.setId(1L);
        r.setFilePath("/data/a.bin");
        r.setFileHref("/profile/a.bin");
        assertEquals(1L, r.getId());
        assertEquals("/data/a.bin", r.getFilePath());
        assertEquals("/profile/a.bin", r.getFileHref());
    }

    @Test
    void 默认值_全null() {
        TempFileRef r = new TempFileRef();
        assertNull(r.getId());
        assertNull(r.getFilePath());
        assertNull(r.getFileHref());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        TempFileRef a = new TempFileRef();
        a.setId(1L);
        a.setFilePath("p");
        TempFileRef b = new TempFileRef();
        b.setId(1L);
        b.setFilePath("p");
        TempFileRef c = new TempFileRef();
        c.setId(1L);
        c.setFilePath("q");
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertNotEquals(a, null);
        assertTrue(a.toString().contains("filePath=p"));
    }
}