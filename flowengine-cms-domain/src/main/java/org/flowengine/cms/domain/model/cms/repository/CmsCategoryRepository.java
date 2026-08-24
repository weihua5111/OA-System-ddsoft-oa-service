package org.flowengine.cms.domain.model.cms.repository;

import org.flowengine.cms.domain.model.cms.entity.CmsCategory;
import org.flowengine.domain.Repository;

import java.util.List;

/**
 * 栏目仓储接口
 */
public interface CmsCategoryRepository extends Repository<CmsCategory, Long> {

    /**
     * 根据站点ID查询所有栏目
     */
    List<CmsCategory> findBySiteId(Long siteId);

    /**
     * 根据父ID查询子栏目
     */
    List<CmsCategory> findByParentId(Long parentId);

    /**
     * 查询栏目树（站点内）
     */
    List<CmsCategory> findTreeBySiteId(Long siteId);

    /**
     * 根据模块查询栏目
     */
    List<CmsCategory> findByModule(String module);

    /**
     * 根据栏目ID列表查询
     */
    List<CmsCategory> findByIds(List<Long> ids);

    /**
     * 更新栏目的文章数量
     */
    void updateArticleCount(Long categoryId, int count);
}