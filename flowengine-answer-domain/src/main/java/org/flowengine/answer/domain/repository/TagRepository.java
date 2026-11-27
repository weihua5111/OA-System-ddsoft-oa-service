package org.flowengine.answer.domain.repository;

import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaTag;

import java.util.List;

/**
 * 标签仓储接口。
 * 20261126-chenweihua：实现在 infrastructure.repository.impl（Task 4）。
 * selectByName + insert 支撑「按名找或建」；name 局部唯一索引兜底并发重名。
 */
public interface TagRepository {

    QaTag selectByName(String name);

    /**
     * 原子幂等插入（ON CONFLICT DO NOTHING）：true=本次插入成功（id 已回填）；
     * false=同名标签已被并发请求创建，调用方需重新 selectByName 取回。
     */
    boolean insertIfAbsent(QaTag t);

    /** 使用次数原子增减（SET use_count = use_count + delta） */
    int incrUseCount(Long id, int delta);

    /** 热门标签：use_count 降序取前 limit */
    List<QaTag> selectHot(int limit);

    List<QaTag> selectByIds(List<Long> ids);

    int softDeleteById(Long id);

    /** 管理端标签分页，keyword 按名模糊 */
    PageResult<QaTag> page(String keyword, int pageNum, int pageSize);
}
