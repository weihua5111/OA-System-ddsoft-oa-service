package org.flowengine.home.domain.model.home.value;

import java.util.List;

/**
 * 选择器内存分页（值对象）。
 *
 * <p>依赖：无（纯 JDK）。被依赖：UserSelectorService / UserSelectorDesignService。
 * 约束：两套口径刻意分立——通用路径不做负页码防护（subList 原样抛
 * IndexOutOfBounds，存量表现），设计端缓存路径页大小非正回落 20、页码小于 1 按第一页。
 */
public final class SelectorPage {

    /** 页大小非正时的回落值，沿用设计端缓存路径存量缺省 */
    private static final int DEFAULT_PAGE_SIZE = 20;

    private SelectorPage() {
    }

    /** 通用内存分页：越界页落空列表；负页码不防护，subList 原样抛 IndexOutOfBounds（存量口径不修） */
    public static <T> List<T> slice(List<T> items, int pageNo, int pageSize) {
        int total = items.size();
        int from = (pageNo - 1) * pageSize;
        return from >= total ? List.of() : items.subList(from, Math.min(from + pageSize, total));
    }

    /** 设计端缓存路径：页大小 <=0 回落 20，页码 <1 按第一页 */
    public static <T> List<T> sliceWithDefaults(List<T> items, int pageNum, int pageSize) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : pageSize;
        int total = items.size();
        int from = Math.max(pageNum - 1, 0) * size;
        return from >= total ? List.of() : items.subList(from, Math.min(from + size, total));
    }
}