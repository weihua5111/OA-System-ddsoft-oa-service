package org.flowengine.okr.application.support;

import org.flowengine.domain.model.common.PageResult;

import java.util.List;

/**
 * okr域内存分页的统一实现。
 *
 * <p>目标与 KR 两条读路径原先各持一份逐字同构的私有 slice，
 * 收进此处保证页码归一（从 1 起）、缺省页大小（10）、越界返回空页
 * 但 total 仍为全量条数——这些口径分散时，同一个列表在两个页面
 * 的翻页行为会悄悄不一致。
 */
public final class OkrPages {

    private OkrPages() {
    }

    /** 内存分页（页码从 1 开始，越界返回空页但 total 保留全量条数）。 */
    public static <T> PageResult<T> slice(List<T> rows, int pageNum, int pageSize) {
        int page = Math.max(1, pageNum);
        int size = pageSize <= 0 ? 10 : pageSize;
        int from = (page - 1) * size;
        if (from >= rows.size()) {
            return PageResult.of(List.of(), rows.size(), page, size);
        }
        int to = Math.min(rows.size(), from + size);
        return PageResult.of(rows.subList(from, to), rows.size(), page, size);
    }
}