package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ExcelSubtable 纯数据聚合行为锁定测试。
 */
@Tag("dev")
@Tag("local")
class ExcelSubtableTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        ExcelSubtable s = ExcelSubtable.builder()
                .id(1L).fileId("f1").excelColumn("C").startNum(2).endNum(10)
                .remark("r").createBy("cb").createTime(t).updateBy("ub").updateTime(t)
                .delFlag("0").tenantCode("t1")
                .build();
        assertEquals(1L, s.getId());
        assertEquals("f1", s.getFileId()); // 现状：fileId 为 String 而非 Long
        assertEquals("C", s.getExcelColumn());
        assertEquals(2, s.getStartNum());
        assertEquals(10, s.getEndNum());
        assertEquals("r", s.getRemark());
        assertEquals("cb", s.getCreateBy());
        assertEquals(t, s.getCreateTime());
        assertEquals("ub", s.getUpdateBy());
        assertEquals(t, s.getUpdateTime());
        assertEquals("0", s.getDelFlag());
        assertEquals("t1", s.getTenantCode());
        s.setEndNum(20);
        assertEquals(20, s.getEndNum());
    }

    @Test
    void 无参构造器_默认值全null() {
        ExcelSubtable s = new ExcelSubtable();
        assertNull(s.getId());
        assertNull(s.getFileId());
        assertNull(s.getStartNum());
        assertNull(s.getEndNum());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        ExcelSubtable a = ExcelSubtable.builder().id(1L).excelColumn("C").build();
        ExcelSubtable b = ExcelSubtable.builder().id(1L).excelColumn("C").build();
        ExcelSubtable c = ExcelSubtable.builder().id(1L).excelColumn("D").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("excelColumn=C"));
    }
}