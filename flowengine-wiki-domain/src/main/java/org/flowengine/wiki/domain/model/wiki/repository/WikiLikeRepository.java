package org.flowengine.wiki.domain.model.wiki.repository;

import org.flowengine.wiki.domain.model.wiki.entity.WikiLike;
import org.flowengine.domain.Repository;

/**
 * 词条点赞仓储接口
 */
public interface WikiLikeRepository extends Repository<WikiLike, Long> {

    /**
     * 根据用户ID和词条ID查询
     */
    WikiLike findByUserIdAndArticleId(Long userId, Long articleId);

    /**
     * 检查是否已点赞
     */
    boolean existsByUserIdAndArticleId(Long userId, Long articleId);

    /**
     * 删除用户点赞
     */
    void deleteByUserIdAndArticleId(Long userId, Long articleId);

    /**
     * 统计词条被点赞次数
     */
    long countByArticleId(Long articleId);
}
