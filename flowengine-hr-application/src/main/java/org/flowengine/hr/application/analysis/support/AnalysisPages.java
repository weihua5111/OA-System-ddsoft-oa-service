package org.flowengine.hr.application.analysis.support;

import org.flowengine.hr.domain.common.PageResult;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/**
 * 聚合全量取数助手（B4-T1）。
 * 20261117-chenweihua：驾驶舱/报表聚合必须突破列表端点 HrPages.MAX_PAGE_SIZE=500 页界
 * （前端 reloadHrData 500 截断在规模数据下聚合失真——需求说明裁决建服务端聚合的企业级正确性）。
 * 仓储 selectPage 本身不设上限（上限收敛在应用层列表服务），此处按 AGG_PAGE_SIZE 循环翻页
 * 取全量：考勤日明细是最大集合（单人单月约 22 行×万人≈22 万行/月），当前是全历史取回、
 * 调用方按月过滤——月范围聚合 SQL 下沉为 B4 后续待办（不改既有域仓储的本任务边界内，
 * 万人×历史月无界增长，规模上量后必须下沉），2000/页循环防单页巨结果集内存尖峰，
 * total 闭合即止。只读消费仓储，不改既有域代码。
 */
public final class AnalysisPages {

    private AnalysisPages() {
    }

    /** 聚合翻页页长（非列表端点口径，不受 HrPages 500 上限约束） */
    public static final int AGG_PAGE_SIZE = 2000;

    /**
     * 全量取数：pageFn(pageNum, pageSize) 逐页累加至 total 闭合或空页。
     * 空表返回空列表（空态不塌陷）；total 为雪花计数 long，不溢出。
     */
    public static <T> List<T> fetchAll(BiFunction<Integer, Integer, PageResult<T>> pageFn) {
        List<T> out = new ArrayList<>();
        int pageNum = 1;
        while (true) {
            PageResult<T> page = pageFn.apply(pageNum, AGG_PAGE_SIZE);
            List<T> rows = page.getRows();
            if (rows == null || rows.isEmpty()) {
                break;
            }
            out.addAll(rows);
            if (out.size() >= page.getTotal()) {
                break;
            }
            pageNum += 1;
        }
        return out;
    }
}
