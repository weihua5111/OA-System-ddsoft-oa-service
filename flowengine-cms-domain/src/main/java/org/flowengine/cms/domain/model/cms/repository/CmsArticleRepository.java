package org.flowengine.cms.domain.model.cms.repository;

import org.flowengine.cms.domain.model.cms.entity.CmsArticle;
import org.flowengine.domain.Repository;

import java.util.List;

/**
 * 文章仓储接口
 */
public interface CmsArticleRepository extends Repository<CmsArticle, Long> {

    /**
     * 根据栏目ID分页查询文章
     */
    List<CmsArticle> findByCategoryId(Long categoryId, int page, int size);

    /**
     * 根据站点ID查询文章
     */
    List<CmsArticle> findBySiteId(Long siteId, int page, int size);

    /**
     * 根据推荐位查询文章
     */
    List<CmsArticle> findByPosid(String posid, int limit);

    /**
     * 查询热门文章
     */
    List<CmsArticle> findHotArticles(Long siteId, int limit);

    /**
     * 查询置顶文章
     */
    List<CmsArticle> findTopArticles(Long siteId);

    /**
     * 更新文章点击数
     */
    void incrementHits(Long id);

    /**
     * 批量更新发布状态
     */
    void batchUpdatePublishStatus(List<Long> ids, String publishStatus);

    /**
     * 批量更新删除标记
     */
    void batchUpdateDelFlag(List<Long> ids, String delFlag);
}