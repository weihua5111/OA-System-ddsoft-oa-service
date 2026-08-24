package org.flowengine.common.result;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 分页结果
 *
 * @author 陈伟华
 */
@Data
public class PageResult<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private List<T> list;

    private Long total;

    private Integer pageNo;

    private Integer pageSize;

    public PageResult() {}

    public PageResult(List<T> list, Long total, Integer pageNo, Integer pageSize) {
        this.list = list;
        this.total = total;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
    }

    public static <T> PageResult<T> of(List<T> list, Long total, Integer pageNo, Integer pageSize) {
        return new PageResult<>(list, total, pageNo, pageSize);
    }

    public static <T> PageResult<T> empty(int pageNo, int pageSize) {
        return new PageResult<>(List.of(), 0L, pageNo, pageSize);
    }
}
