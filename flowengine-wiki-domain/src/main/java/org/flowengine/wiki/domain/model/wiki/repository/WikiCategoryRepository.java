package org.flowengine.wiki.domain.model.wiki.repository;

import org.flowengine.wiki.domain.model.wiki.entity.WikiCategory;
import org.flowengine.domain.Repository;

import java.util.List;

/**
 * 词条分类仓储接口
 */
public interface WikiCategoryRepository extends Repository<WikiCategory, Long> {

    /**
     * 根据父级ID查询分类列表
     */
    List<WikiCategory> findByParentId(Long parentId);

    /**
     * 根据分类编码查询
     */
    WikiCategory findByCategoryCode(String categoryCode);

    /**
     * 查询所有启用的分类
     */
    List<WikiCategory> findAllEnabled();

    /**
     * 查询热门分类(按词条数量排序)
     */
    List<WikiCategory> findHotCategories(int limit);

    /**
     * 更新词条数量
     */
    void incrementEntryCount(Long id);

    /**
     * 递减词条数量
     */
    void decrementEntryCount(Long id);
}
