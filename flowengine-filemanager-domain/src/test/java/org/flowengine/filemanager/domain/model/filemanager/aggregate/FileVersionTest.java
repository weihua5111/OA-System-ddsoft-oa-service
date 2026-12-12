package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileVersion 聚合行为锁定测试（只锁现状；@Data+@Builder 无公开无参构造器）。
 */
@Tag("dev")
@Tag("local")
class FileVersionTest {

    @Test
    void 当前版本判定_null视为非当前() {
        FileVersion v = FileVersion.builder().build();
        assertFalse(v.isCurrent());
        v.setIsCurrent(1);
        assertTrue(v.isCurrent());
        v.setIsCurrent(0);
        assertFalse(v.isCurrent());
        v.setIsCurrent(2);
        assertFalse(v.isCurrent()); // 仅字面 1 算当前
    }

    @Test
    void 当前版本流转() {
        FileVersion v = FileVersion.builder().build();
        v.setCurrent();
        assertEquals(1, v.getIsCurrent());
        assertTrue(v.isCurrent());
        v.setNotCurrent();
        assertEquals(0, v.getIsCurrent());
        assertFalse(v.isCurrent());
    }

    @Test
    void builder与setter_字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileVersion v = FileVersion.builder()
                .id(1L).fileId(2L).versionNum(3).fileName("a.docx").fileSize(100L)
                .fileSuffix("docx").filePath("/p").fileHref("/h")
                .versionType(FileVersion.TYPE_MANUAL).changeDesc("改")
                .createBy("u1").createTime(t).isCurrent(1)
                .build();
        assertEquals(1L, v.getId());
        assertEquals(2L, v.getFileId());
        assertEquals(3, v.getVersionNum());
        assertEquals("a.docx", v.getFileName());
        assertEquals(100L, v.getFileSize());
        assertEquals("docx", v.getFileSuffix());
        assertEquals("/p", v.getFilePath());
        assertEquals("/h", v.getFileHref());
        assertEquals("manual", v.getVersionType());
        assertEquals("改", v.getChangeDesc());
        assertEquals("u1", v.getCreateBy());
        assertEquals(t, v.getCreateTime());
        assertEquals(1, v.getIsCurrent());
        v.setVersionType(FileVersion.TYPE_UPDATE);
        v.setVersionNum(4);
        assertEquals("update", v.getVersionType());
        assertEquals(4, v.getVersionNum());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        FileVersion a = FileVersion.builder().id(1L).versionNum(1).build();
        FileVersion b = FileVersion.builder().id(1L).versionNum(1).build();
        FileVersion c = FileVersion.builder().id(1L).versionNum(2).build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("versionNum=1"));
    }

    @Test
    void 版本类型常量口径() {
        assertEquals("manual", FileVersion.TYPE_MANUAL);
        assertEquals("update", FileVersion.TYPE_UPDATE);
    }
}