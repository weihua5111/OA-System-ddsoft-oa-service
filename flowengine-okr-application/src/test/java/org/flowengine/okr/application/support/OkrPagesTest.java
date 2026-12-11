package org.flowengine.okr.application.support;

import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 内存分页统一口径测试。目标与 KR 两条读路径共用此实现，
 * 页码归一、缺省页大小、越界空页但 total 保留全量——这些口径必须一致。
 */
@Tag("dev")
class OkrPagesTest {

    private final List<Integer> rows = List.of(1, 2, 3, 4, 5, 6, 7);

    @Test
    void 正常翻页() {
        PageResult<Integer> p = OkrPages.slice(rows, 2, 3);
        assertEquals(List.of(4, 5, 6), p.getRows());
        assertEquals(7, p.getTotal());
    }

    @Test
    void 页码从1起且非正页码归一为1() {
        assertEquals(List.of(1, 2, 3), OkrPages.slice(rows, 0, 3).getRows());
        assertEquals(List.of(1, 2, 3), OkrPages.slice(rows, -5, 3).getRows());
    }

    @Test
    void 非正页大小缺省10() {
        assertEquals(rows, OkrPages.slice(rows, 1, 0).getRows());
        assertEquals(rows, OkrPages.slice(rows, 1, -1).getRows());
    }

    @Test
    void 越界返回空页但total保留全量() {
        PageResult<Integer> p = OkrPages.slice(rows, 99, 3);
        assertTrue(p.getRows().isEmpty());
        assertEquals(7, p.getTotal(), "越界页 total 仍是全量条数，前端翻页器靠它算页数");
    }

    @Test
    void 末页不足一页取剩余() {
        assertEquals(List.of(7), OkrPages.slice(rows, 3, 3).getRows());
    }

    @Test
    void 空列表任何页都是空() {
        assertTrue(OkrPages.slice(List.of(), 1, 10).getRows().isEmpty());
        assertEquals(0, OkrPages.slice(List.of(), 1, 10).getTotal());
    }
}