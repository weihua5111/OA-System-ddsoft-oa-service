package org.flowengine.dataquery.domain.common;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 分页结果（本模块自用）。
 * 20261116-chenweihua：字段名与 flowengine 全站 TableDataInfo 对齐（rows/total），
 * Controller 直接 new TableDataInfo<>(result.getRows(), result.getTotal())。
 */
@Data
public class PageResult<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private List<T> rows;

    private long total;

    private int pageNum;

    private int pageSize;

    private int pages;

    public static <T> PageResult<T> of(List<T> rows, long total, int pageNum, int pageSize) {
        PageResult<T> result = new PageResult<>();
        result.rows = rows;
        result.total = total;
        result.pageNum = pageNum;
        result.pageSize = pageSize;
        result.pages = pageSize <= 0 ? 0 : (int) ((total + pageSize - 1) / pageSize);
        return result;
    }

    public static <T> PageResult<T> empty(int pageNum, int pageSize) {
        return of(List.of(), 0L, pageNum, pageSize);
    }
}
