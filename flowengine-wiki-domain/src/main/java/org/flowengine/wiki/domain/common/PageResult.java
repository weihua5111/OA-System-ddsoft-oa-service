package org.flowengine.wiki.domain.common;

import java.util.Collections;
import java.util.List;

/**
 * 领域层分页结果。
 * 20261127-chenweihua：照 answer 域同名类——仓储签名不能出现 MyBatis 的 IPage，
 * 否则领域层被迫依赖持久化框架，脱离数据库就无法单测。
 *
 * <p>rows 允许为空但绝不为 null：列表空态是最常见场景，返回 null 会让调用方直接空指针。
 *
 * @param <T> 行数据类型
 */
public final class PageResult<T> {

    private final List<T> rows;
    private final long total;
    private final int pageNum;
    private final int pageSize;

    private PageResult(List<T> rows, long total, int pageNum, int pageSize) {
        this.rows = rows == null ? Collections.emptyList() : rows;
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
    }

    public static <T> PageResult<T> of(List<T> rows, long total, int pageNum, int pageSize) {
        return new PageResult<>(rows, total, pageNum, pageSize);
    }

    public static <T> PageResult<T> empty(int pageNum, int pageSize) {
        return new PageResult<>(Collections.emptyList(), 0L, pageNum, pageSize);
    }

    public List<T> getRows() {
        return rows;
    }

    public long getTotal() {
        return total;
    }

    public int getPageNum() {
        return pageNum;
    }

    public int getPageSize() {
        return pageSize;
    }
}
