package org.flowengine.dataquery.domain.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 列定义值对象单元测试：Excel 列字母换算与「同序」判定。
 */
@Tag("dev")
@Tag("local")
class ColumnDefTest {

    @Test
    void 列字母_0到26与进位() {
        assertEquals("A", ColumnDef.columnLetter(0));
        assertEquals("Z", ColumnDef.columnLetter(25));
        assertEquals("AA", ColumnDef.columnLetter(26));
        assertEquals("AB", ColumnDef.columnLetter(27));
        assertEquals("AZ", ColumnDef.columnLetter(51));
        assertEquals("BA", ColumnDef.columnLetter(52));
        assertEquals("ZZ", ColumnDef.columnLetter(701));
        assertEquals("AAA", ColumnDef.columnLetter(702));
    }

    @Test
    void 列字母_负下标落问号() {
        assertEquals("?", ColumnDef.columnLetter(-1));
    }

    @Test
    void 工厂_自动回填列字母() {
        ColumnDef column = ColumnDef.of(26, "姓名");
        assertEquals(26, column.getIdx());
        assertEquals("姓名", column.getName());
        assertEquals("AA", column.getLetter());
    }

    @Test
    void 同序_null与长度不同即不同() {
        assertFalse(ColumnDef.sameOrder(null, List.of()));
        assertFalse(ColumnDef.sameOrder(List.of(), null));
        assertFalse(ColumnDef.sameOrder(List.of(ColumnDef.of(0, "甲")), List.of()));
    }

    @Test
    void 同序_只比下标顺序列名不参与() {
        assertTrue(ColumnDef.sameOrder(
                List.of(ColumnDef.of(0, "甲"), ColumnDef.of(1, "乙")),
                List.of(ColumnDef.of(0, "改名"), ColumnDef.of(1, "也改名"))));
        assertFalse(ColumnDef.sameOrder(
                List.of(ColumnDef.of(0, "甲"), ColumnDef.of(1, "乙")),
                List.of(ColumnDef.of(1, "乙"), ColumnDef.of(0, "甲"))));
    }

    @Test
    void 同序_两套空列视为相同() {
        assertTrue(ColumnDef.sameOrder(List.of(), List.of()));
    }
}