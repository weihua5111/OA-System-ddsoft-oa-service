package org.flowengine.domain.model.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.List;

/**
 * 通用分页结果（领域层分页模型，替代 application 层对 MyBatis-Plus {@code IPage}/{@code Page} 的直接依赖）
 * <p>
 * 本类型只承载业务关心的 4 个字段（records/total/current/size），刻意去除
 * MyBatis-Plus 特有的 {@code pages/searchCount/optimizeCount/orders} 等框架元数据，
 * 让 application 不必关心底层分页实现细节。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PageResult<T> {

    /** 当前页数据 */
    private List<T> records;

    /** 总记录数 */
    private long total;

    /** 当前页码（1-based） */
    private long current;

    /** 每页大小 */
    private long size;

    /** 空分页（records 为空集合，避免上层 NPE） */
    public static <T> PageResult<T> empty() {
        return new PageResult<>(Collections.emptyList(), 0L, 1L, 0L);
    }
}