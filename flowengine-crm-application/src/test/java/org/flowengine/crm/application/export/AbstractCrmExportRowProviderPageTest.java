package org.flowengine.crm.application.export;

import org.flowengine.crm.domain.common.PageResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261106-chenweihua（审计 B4）：内存分页导出的越界批次测试。
 *
 * <p>意图：业绩提成与员工绩效两个导出把全量取回内存后再切片，原先各写一遍
 * {@code (pageNum - 1) * pageSize}。两个 int 相乘，前端传 {@code pageNum=30000000}
 * 就溢出成负数，{@code subList(负数, …)} 抛 IndexOutOfBoundsException ——
 * 一条完全由请求参数控制的 500。修好后「批次超出范围」的语义是这一批没数据，
 * 不是服务端出错，所以这里既钉住正常批次没被改动，也钉住边界批次给的是空页。
 *
 * <p>不包 assertDoesNotThrow：越界一旦再抛异常，用例会以那条异常本身失败，
 * 证据是一样的，少一层噪音。
 */
@Tag("dev")
@Tag("local")
class AbstractCrmExportRowProviderPageTest {

    private static List<String> rows(int count) {
        List<String> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add("r" + i);
        }
        return list;
    }

    @Test
    void 正常批次_行与总数都不变() {
        PageResult<String> first = AbstractCrmExportRowProvider.pageFromList(rows(5), 1, 2);
        assertEquals(List.of("r0", "r1"), first.getRows());
        assertEquals(5L, first.getTotal());

        PageResult<String> last = AbstractCrmExportRowProvider.pageFromList(rows(5), 3, 2);
        assertEquals(List.of("r4"), last.getRows());
        assertEquals(5L, last.getTotal());
    }

    @Test
    void 批次超出范围_返回空而不是越界异常() {
        PageResult<String> beyond = AbstractCrmExportRowProvider.pageFromList(rows(5), 4, 2);
        assertTrue(beyond.getRows().isEmpty());
        assertEquals(5L, beyond.getTotal());
    }

    @Test
    void 大页码乘积溢出_返回空而不是500() {
        // 修复前：(30000000 - 1) * 100 溢出为负 → subList(负数) 抛 IndexOutOfBoundsException
        PageResult<String> overflow = AbstractCrmExportRowProvider.pageFromList(rows(5), 30_000_000, 100);
        assertTrue(overflow.getRows().isEmpty());
        assertEquals(5L, overflow.getTotal());

        PageResult<String> max =
                AbstractCrmExportRowProvider.pageFromList(rows(120), Integer.MAX_VALUE, Integer.MAX_VALUE);
        assertTrue(max.getRows().isEmpty());
    }

    @Test
    void 非法入参_按第一页处理_与列表接口口径一致() {
        assertEquals(List.of("r0", "r1"),
                AbstractCrmExportRowProvider.pageFromList(rows(5), 0, 2).getRows());
        assertEquals(List.of("r0", "r1"),
                AbstractCrmExportRowProvider.pageFromList(rows(5), -3, 2).getRows());
    }

    @Test
    void 每批条数为0_不除零也不死循环_给出全量() {
        PageResult<String> all = AbstractCrmExportRowProvider.pageFromList(rows(5), 1, 0);
        assertEquals(5, all.getRows().size());
    }

    @Test
    void 全量为null_返回空集合_不是null() {
        PageResult<String> empty = AbstractCrmExportRowProvider.pageFromList(null, 1, 50);
        assertEquals(Collections.emptyList(), empty.getRows());
        assertEquals(0L, empty.getTotal());
    }

    @Test
    void 总数取的是真实行数_不是本页行数() {
        // 导出任务靠 total 判断还有没有下一批，写成本页行数会让任务在第一页就收尾
        PageResult<String> page = AbstractCrmExportRowProvider.pageFromList(rows(97), 2, 50);
        assertEquals(47, page.getRows().size());
        assertEquals(97L, page.getTotal());
        assertEquals(50, AbstractCrmExportRowProvider.pageFromList(rows(97), 1, 50).getRows().size());
    }
}
