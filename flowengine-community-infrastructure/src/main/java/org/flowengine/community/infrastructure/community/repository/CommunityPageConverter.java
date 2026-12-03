package org.flowengine.community.infrastructure.community.repository;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;

import java.util.List;

/**
 * 分页对象转换器（仅 infrastructure 可见）。
 *
 * <p>领域端口使用 {@link PageRequest}/{@link PageResult}，
 * MyBatis-Plus 的 {@link Page}/{@link IPage} 连同 PO 一起锁在适配器内。
 */
public final class CommunityPageConverter {

    private CommunityPageConverter() {
    }

    public static <T> Page<T> toPage(PageRequest request) {
        int pageNo = request == null || request.getPageNo() < 1 ? 1 : request.getPageNo();
        int pageSize = request == null || request.getPageSize() < 1 ? 10 : request.getPageSize();
        return new Page<>(pageNo, pageSize);
    }

    public static <P, D> PageResult<D> toPageResult(IPage<P> source, Class<D> domainType) {
        if (source == null) {
            return new PageResult<>(List.of(), 0L);
        }
        List<D> records = source.getRecords().stream()
                .map(record -> BeanUtil.copyProperties(record, domainType))
                .toList();
        return new PageResult<>(records, source.getTotal());
    }
}
