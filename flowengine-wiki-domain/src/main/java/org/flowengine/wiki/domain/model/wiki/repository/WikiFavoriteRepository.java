package org.flowengine.wiki.domain.model.wiki.repository;

import org.flowengine.wiki.domain.model.wiki.entity.WikiFavorite;
import org.flowengine.domain.Repository;

import java.util.List;

/**
 * 词条收藏仓储接口
 */
public interface WikiFavoriteRepository extends Repository<WikiFavorite, Long> {

    /**
     * 根据用户ID查询收藏列表
     */
    List<WikiFavorite> findByUserId(Long userId, int page, int size);

    /**
     * 根据用户ID和词条ID查询
     */
    WikiFavorite findByUserIdAndArticleId(Long userId, Long articleId);

    /**
     * 检查是否已收藏
     */
    boolean existsByUserIdAndArticleId(Long userId, Long articleId);

    /**
     * 删除用户收藏
     */
    void deleteByUserIdAndArticleId(Long userId, Long articleId);

    /**
     * 统计用户收藏数量
     */
    long countByUserId(Long userId);

    /**
     * 统计词条被收藏次数
     */
    long countByArticleId(Long articleId);
}
