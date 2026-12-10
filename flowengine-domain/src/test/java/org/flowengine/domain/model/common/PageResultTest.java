package org.flowengine.domain.model.common;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T7 分页外壳纯规则测试（随六域 PageResult 合并迁至共享内核，覆盖唯一权威）。
 * 钉住：rows 允许为空但绝不为 null（空态白屏防线）；empty 工厂 total=0；of 透传分页参数。
 */
@Tag("dev")
class PageResultTest {

    @Test
    void of_null行集_收敛为空列表而非null() {
        PageResult<String> page = PageResult.of(null, 0L, 1, 20);
        assertNotNull(page.getRows(), "rows 绝不为 null —— 调用方 rows.size() 不能空指针");
        assertTrue(page.getRows().isEmpty());
        assertEquals(1, page.getPageNum());
        assertEquals(20, page.getPageSize());
    }

    @Test
    void of_正常行集_total与参数透传() {
        PageResult<String> page = PageResult.of(List.of("a", "b"), 97L, 3, 2);
        assertEquals(List.of("a", "b"), page.getRows());
        assertEquals(97L, page.getTotal());
        assertEquals(3, page.getPageNum());
        assertEquals(2, page.getPageSize());
    }

    @Test
    void empty_空态_total为0() {
        PageResult<String> page = PageResult.empty(2, 50);
        assertTrue(page.getRows().isEmpty());
        assertEquals(0L, page.getTotal());
        assertEquals(2, page.getPageNum());
        assertEquals(50, page.getPageSize());
    }
}