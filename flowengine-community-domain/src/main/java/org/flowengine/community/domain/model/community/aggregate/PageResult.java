package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.List;

/**
 * 领域分页结果。
 *
 * <p>保留 records/total 两个与原 MyBatis IPage 同名的方法，
 * application 层原有 getRecords()/getTotal() 调用无需改动语义。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {

    private List<T> records;

    private long total;

    public List<T> getRecords() {
        return records == null ? Collections.emptyList() : records;
    }
}
