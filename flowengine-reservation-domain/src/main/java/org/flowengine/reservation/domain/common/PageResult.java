package org.flowengine.reservation.domain.common;

import java.util.Collections;
import java.util.List;

/**
 * 领域层分页结果。
 * 20261007-chenweihua：仓储接口不能把 MyBatis 的 {@code IPage} 泄漏到签名里——
 * 一旦泄漏，领域层就得 import MyBatis，而领域层要能脱离数据库框架被单测覆盖。
 * 这是编码规范 §5.3 的硬要求，也是本模块新代码的统一口径。
 *
 * <p>rows 允许为空但绝不为 null：列表页空态是最常见的场景，
 * 返回 null 会让调用方 {@code rows.size()} 直接空指针，而空指针发生在分页查询里时，
 * 表现是整页白屏，从日志完全看不出是查询没数据还是代码写错了。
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
