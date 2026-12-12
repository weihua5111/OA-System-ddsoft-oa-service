package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * OfficePdfConversion 纯数据聚合行为锁定测试。
 */
@Tag("dev")
@Tag("local")
class OfficePdfConversionTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        OfficePdfConversion c = OfficePdfConversion.builder()
                .id(1L).taskId("task1").sourceFileId(2L).sourceFileUrl("/s/a.docx")
                .targetPdfUrl("/t/a.pdf").conversionStatus("converting").errorMsg("e")
                .createTime(t).updateTime(t)
                .build();
        assertEquals(1L, c.getId());
        assertEquals("task1", c.getTaskId());
        assertEquals(2L, c.getSourceFileId());
        assertEquals("/s/a.docx", c.getSourceFileUrl());
        assertEquals("/t/a.pdf", c.getTargetPdfUrl());
        assertEquals("converting", c.getConversionStatus());
        assertEquals("e", c.getErrorMsg());
        assertEquals(t, c.getCreateTime());
        assertEquals(t, c.getUpdateTime());
        c.setConversionStatus("completed");
        assertEquals("completed", c.getConversionStatus());
    }

    @Test
    void 无参与全参构造器_默认值口径() {
        OfficePdfConversion c = new OfficePdfConversion();
        assertNull(c.getId()); // 口径：主键 insert 后由持久化层回填
        assertNull(c.getConversionStatus());
        OfficePdfConversion full = new OfficePdfConversion(1L, "t", 2L, "s", "p",
                "failed", "err", null, null);
        assertEquals("failed", full.getConversionStatus());
        assertEquals("err", full.getErrorMsg());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        OfficePdfConversion a = OfficePdfConversion.builder().id(1L).taskId("t").build();
        OfficePdfConversion b = OfficePdfConversion.builder().id(1L).taskId("t").build();
        OfficePdfConversion c = OfficePdfConversion.builder().id(1L).taskId("x").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("taskId=t"));
    }
}