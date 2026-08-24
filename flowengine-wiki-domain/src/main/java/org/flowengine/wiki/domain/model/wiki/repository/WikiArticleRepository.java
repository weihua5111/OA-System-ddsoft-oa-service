package org.flowengine.wiki.domain.model.wiki.repository;

import org.flowengine.wiki.domain.model.wiki.entity.WikiArticle;
import org.flowengine.domain.Repository;

import java.util.List;

/**
 * 词条仓储接口
 */
public interface WikiArticleRepository extends Repository<WikiArticle, Long> {

    /**
     * 根据分类ID分页查询词条
     */
    List<WikiArticle> findByCategoryId(Long categoryId, int page, int size);

    /**
     * 根据关键词搜索词条
     */
    List<WikiArticle> searchByKeyword(String keyword, int page, int size);

    /**
     * 查询用户创建的词条
     */
    List<WikiArticle> findByUserId(Long userId, int page, int size);

    /**
     * 查询热门词条
     */
    List<WikiArticle> findHotArticles(int limit);

    /**
     * 查询最新词条
     */
    List<WikiArticle> findLatestArticles(int limit);

    /**
     * 查询置顶词条
     */
    List<WikiArticle> findTopArticles();

    /**
     * 查询精华词条
     */
    List<WikiArticle> findEssenceArticles(int limit);

    /**
     * 更新阅读次数
     */
    void incrementReadCount(Long id);

    /**
     * 更新点赞次数
     */
    void incrementLikeCount(Long id);

    /**
     * 更新收藏次数
     */
    void incrementFavoriteCount(Long id);

    /**
     * 递减收藏次数
     */
    void decrementFavoriteCount(Long id);

    /**
     * 根据状态查询词条
     */
    List<WikiArticle> findByStatus(String status, int page, int size);

    /**
     * 查询分类下词条数量
     */
    long countByCategoryId(Long categoryId);

    /**
     * 查询用户词条数量
     */
    long countByUserId(Long userId);
}
