package org.flowengine.home.domain.model.home.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 选择器内存分页值对象单元测试。
 * 锁定越界空页、负页码不防护的存量口径、设计端页大小回落 20 与页码兜底。
 */
@Tag("dev")
@Tag("local")
class SelectorPageTest {

    private static final List<Integer> ITEMS = IntStream.rangeClosed(1, 25).boxed().toList();

    @Test
    void 通用分页_整页与末页截取() {
        assertEquals(List.of(1, 2, 3), SelectorPage.slice(ITEMS, 1, 3));
        assertEquals(List.of(25), SelectorPage.slice(ITEMS, 9, 3));
    }

    @Test
    void 通用分页_越界页落空列表() {
        assertTrue(SelectorPage.slice(ITEMS, 10, 3).isEmpty());
        assertTrue(SelectorPage.slice(List.of(), 1, 10).isEmpty());
    }

    @Test
    void 通用分页_负页码抛IndexOutOfBounds存量口径() {
        assertThrows(IndexOutOfBoundsException.class, () -> SelectorPage.slice(ITEMS, 0, 10));
    }

    @Test
    void 通用分页_页大小大于总量取全部() {
        assertEquals(ITEMS, SelectorPage.slice(ITEMS, 1, 100));
    }

    @Test
    void 设计端分页_页大小非正回落20() {
        assertEquals(20, SelectorPage.sliceWithDefaults(ITEMS, 1, 0).size());
        assertEquals(20, SelectorPage.sliceWithDefaults(ITEMS, 1, -5).size());
        assertEquals(List.of(21, 22, 23, 24, 25), SelectorPage.sliceWithDefaults(ITEMS, 2, 0));
    }

    @Test
    void 设计端分页_页码小于1按第一页() {
        assertEquals(List.of(1, 2), SelectorPage.sliceWithDefaults(ITEMS, 0, 2));
        assertEquals(List.of(1, 2), SelectorPage.sliceWithDefaults(ITEMS, -3, 2));
    }

    @Test
    void 设计端分页_越界页落空列表() {
        assertTrue(SelectorPage.sliceWithDefaults(ITEMS, 5, 10).isEmpty());
        assertTrue(SelectorPage.sliceWithDefaults(List.of(), 1, 10).isEmpty());
    }

    @Test
    void 设计端分页_恰好整除边界() {
        assertEquals(List.of(21, 22, 23, 24, 25), SelectorPage.sliceWithDefaults(ITEMS, 3, 10));
        assertTrue(SelectorPage.sliceWithDefaults(ITEMS, 4, 10).isEmpty());
    }
}