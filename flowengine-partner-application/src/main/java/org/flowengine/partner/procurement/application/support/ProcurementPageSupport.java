package org.flowengine.partner.procurement.application.support;

import org.flowengine.partner.domain.common.PageResult;

import java.util.ArrayList;
import java.util.List;

/**
 * 采购域门户投影内存分页支撑（契约 00 卷 pageSize 上限 500 缺省 10）。
 * 20261117-chenweihua：门户投影先按身份/过滤裁剪再内存分页（demo 规模小，selectAll 后聚合）；
 * 与内部 list 的仓储分页口径一致（pageNum≤0→1、pageSize≤0→10、>500→500）。
 */
public final class ProcurementPageSupport {

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    private ProcurementPageSupport() {
    }

    public static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    public static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }

    /** 已裁剪/排序的列表内存分页（total 为裁剪后总数） */
    public static <T> PageResult<T> paginate(List<T> list, int pageNum, int pageSize) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        List<T> rows = list == null ? new ArrayList<>() : list;
        long total = rows.size();
        int from = (pn - 1) * ps;
        if (from >= rows.size()) {
            return PageResult.of(new ArrayList<>(), total, pn, ps);
        }
        int to = Math.min(from + ps, rows.size());
        return PageResult.of(new ArrayList<>(rows.subList(from, to)), total, pn, ps);
    }
}