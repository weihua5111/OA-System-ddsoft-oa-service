package org.flowengine.audit.domain.model.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 分页结果（领域层自有类型，不依赖任何 Web 框架的分页对象）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageData<T> {

    private List<T> rows;

    private long total;

    private int pageNum;

    private int pageSize;

    public static <T> PageData<T> empty(int pageNum, int pageSize) {
        return new PageData<>(List.of(), 0L, pageNum, pageSize);
    }
}