package org.flowengine.hr.application.analysis.support;

import org.flowengine.hr.domain.common.PageResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B4-T1 R1 修复轮——AnalysisPages 突破页界核心机制钉死：
 * 满页+余页双页 fixture（total 闭合即止、页码递增、AGG_PAGE_SIZE=2000 不受列表 500 页界约束）、
 * total 未闭合时空页终止防死循环、空表空态不塌陷、单页恰好满页 total 闭合不多取下一页。
 * pageFn mock 不连真实库（tdd-standard）。
 */
@Tag("dev")
class AnalysisPagesTest {

    @SuppressWarnings("unchecked")
    private static BiFunction<Integer, Integer, PageResult<String>> pageFn() {
        return mock(BiFunction.class);
    }

    private static List<String> rows(int count, int offset) {
        List<String> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            out.add("r" + (offset + i));
        }
        return out;
    }

    @Test
    void fetchAll_满页加余页_total闭合且页码递增() {
        BiFunction<Integer, Integer, PageResult<String>> fn = pageFn();
        when(fn.apply(1, 2000)).thenReturn(PageResult.of(rows(2000, 0), 2003, 1, 2000));
        when(fn.apply(2, 2000)).thenReturn(PageResult.of(rows(3, 2000), 2003, 2, 2000));
        List<String> all = AnalysisPages.fetchAll(fn);
        assertEquals(2003, all.size(), "双页累加突破单页界，total 闭合");
        assertEquals("r0", all.get(0), "页序保持");
        assertEquals("r1999", all.get(1999));
        assertEquals("r2000", all.get(2000), "第二页余行接续");
        assertEquals("r2002", all.get(2002));
        verify(fn, times(1)).apply(1, AnalysisPages.AGG_PAGE_SIZE);
        verify(fn, times(1)).apply(2, AnalysisPages.AGG_PAGE_SIZE);
        verifyNoMoreInteractions(fn);
    }

    @Test
    void fetchAll_total未闭合_空页终止防死循环() {
        BiFunction<Integer, Integer, PageResult<String>> fn = pageFn();
        when(fn.apply(1, 2000)).thenReturn(PageResult.of(rows(2000, 0), 999999, 1, 2000));
        when(fn.apply(2, 2000)).thenReturn(PageResult.empty(2, 2000));
        List<String> all = AnalysisPages.fetchAll(fn);
        assertEquals(2000, all.size(), "total 虚高时空页兜底终止，已取行不丢");
        verify(fn, times(1)).apply(1, AnalysisPages.AGG_PAGE_SIZE);
        verify(fn, times(1)).apply(2, AnalysisPages.AGG_PAGE_SIZE);
        verifyNoMoreInteractions(fn);
    }

    @Test
    void fetchAll_空表_返回空列表不塌陷() {
        BiFunction<Integer, Integer, PageResult<String>> fn = pageFn();
        when(fn.apply(1, 2000)).thenReturn(PageResult.empty(1, 2000));
        assertTrue(AnalysisPages.fetchAll(fn).isEmpty(), "空表空态返回空列表");
        verify(fn, times(1)).apply(1, AnalysisPages.AGG_PAGE_SIZE);
        verifyNoMoreInteractions(fn);
    }

    @Test
    void fetchAll_单页恰好满页_total闭合不取下一页() {
        BiFunction<Integer, Integer, PageResult<String>> fn = pageFn();
        when(fn.apply(1, 2000)).thenReturn(PageResult.of(rows(2000, 0), 2000, 1, 2000));
        assertEquals(2000, AnalysisPages.fetchAll(fn).size());
        verify(fn, times(1)).apply(1, AnalysisPages.AGG_PAGE_SIZE);
        verifyNoMoreInteractions(fn);
    }
}
