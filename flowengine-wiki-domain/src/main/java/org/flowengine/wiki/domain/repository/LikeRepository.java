package org.flowengine.wiki.domain.repository;

import org.flowengine.wiki.domain.entity.WikiLike;

import java.util.List;
import java.util.Set;

/**
 * 点赞仓储端口。
 * 20261127-chenweihua：语义与收藏一致（幂等新增、按影响行数决定计数增减）。
 */
public interface LikeRepository {

    boolean insertIfAbsent(WikiLike like);

    int softDelete(Long userId, Long articleId);

    Set<Long> selectLikedArticleIds(Long userId, List<Long> articleIds);

    int softDeleteByArticleId(Long articleId);
}
