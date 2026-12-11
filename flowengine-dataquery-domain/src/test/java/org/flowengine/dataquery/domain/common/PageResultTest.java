package org.flowengine.dataquery.domain.common;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 分页结果单元测试：页码 / 页大小钳制口径与页数计算。
 */
@Tag("dev")
@Tag("local")
class PageResultTest {

    @Test
    void 页码_下限钳到1() {
        assertEquals(1, PageResult.clampPageNum(0));
        assertEquals(1, PageResult.clampPageNum(-5));
        assertEquals(1, PageResult.clampPageNum(Integer.MIN_VALUE));
        assertEquals(3, PageResult.clampPageNum(3));
    }

    @Test
    void 页大小_钳到1至100() {
        assertEquals(1, PageResult.clampPageSize(0));
        assertEquals(1, PageResult.clampPageSize(Integer.MIN_VALUE));
        assertEquals(100, PageResult.clampPageSize(100000));
        assertEquals(100, PageResult.clampPageSize(Integer.MAX_VALUE));
        assertEquals(50, PageResult.clampPageSize(50));
    }

    @Test
    void 页数_向上取整() {
        assertEquals(3, PageResult.of(List.of(), 21, 1, 10).getPages());
        assertEquals(0, PageResult.of(List.of(), 0, 1, 10).getPages());
    }

    @Test
    void 空页_rows不为null() {
        PageResult<String> empty = PageResult.empty(1, 10);
        assertNotNull(empty.getRows());
        assertTrue(empty.getRows().isEmpty());
    }
}