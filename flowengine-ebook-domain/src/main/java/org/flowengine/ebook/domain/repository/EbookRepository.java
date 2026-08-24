package org.flowengine.ebook.domain.repository;

import org.flowengine.domain.port.IRepository;
import org.flowengine.ebook.domain.model.ebook.aggregate.Ebook;

import java.util.List;

/**
 * 电子书仓储接口
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
public interface EbookRepository extends IRepository<Ebook, String> {

    /**
     * 根据分类查询电子书列表
     */
    List<Ebook> findByCategoryId(String categoryId);

    /**
     * 根据栏目查询电子书列表
     */
    List<Ebook> findByColumnId(String columnId);

    /**
     * 根据是否公开查询电子书列表
     */
    List<Ebook> findByPublicFlag(String publicFlag);

    /**
     * 统计某分类下的电子书数量
     */
    Long countByCategoryId(String categoryId);

    /**
     * 搜索电子书（按标题）
     */
    List<Ebook> searchByTitle(String keyword);
}