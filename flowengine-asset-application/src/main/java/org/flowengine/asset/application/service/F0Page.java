package org.flowengine.asset.application.service;

import org.flowengine.domain.model.common.PageResult;

import java.util.function.Function;

/**
 * 分页出参转换。为什么独立工具：PageResult 是全仓共享且不提供 map，
 * 在每个服务里手写 rows.stream().map().toList() 既啰嗦又易错，集中一处按统一口径转换。
 */
public final class F0Page {

    private F0Page() {
    }

    public static <E, V> PageResult<V> map(PageResult<E> page, Function<E, V> converter) {
        return PageResult.of(page.getRows().stream().map(converter).toList(),
                page.getTotal(), page.getPageNum(), page.getPageSize());
    }
}
