package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ExcelCellPosition 纯数据聚合行为锁定测试。
 */
@Tag("dev")
@Tag("local")
class ExcelCellPositionTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        ExcelCellPosition p = ExcelCellPosition.builder()
                .id(1L).uniqueId("uq1").fileNum("fn1").sheetName("Sheet1")
                .cellColmn("B").cellRowNum(3).cellValue("v").remark("r")
                .createBy("cb").createTime(t).updateBy("ub").updateTime(t)
                .delFlag("0").tenantCode("t1")
                .build();
        assertEquals(1L, p.getId());
        assertEquals("uq1", p.getUniqueId());
        assertEquals("fn1", p.getFileNum());
        assertEquals("Sheet1", p.getSheetName());
        assertEquals("B", p.getCellColmn()); // 现状拼写即 cellColmn
        assertEquals(3, p.getCellRowNum());
        assertEquals("v", p.getCellValue());
        assertEquals("r", p.getRemark());
        assertEquals("cb", p.getCreateBy());
        assertEquals(t, p.getCreateTime());
        assertEquals("ub", p.getUpdateBy());
        assertEquals(t, p.getUpdateTime());
        assertEquals("0", p.getDelFlag());
        assertEquals("t1", p.getTenantCode());
        p.setCellValue("v2");
        assertEquals("v2", p.getCellValue());
    }

    @Test
    void 无参构造器_默认值全null() {
        ExcelCellPosition p = new ExcelCellPosition();
        assertNull(p.getId());
        assertNull(p.getCellRowNum());
        assertNull(p.getCellValue());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        ExcelCellPosition a = ExcelCellPosition.builder().id(1L).cellValue("v").build();
        ExcelCellPosition b = ExcelCellPosition.builder().id(1L).cellValue("v").build();
        ExcelCellPosition c = ExcelCellPosition.builder().id(1L).cellValue("x").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("cellValue=v"));
    }
}