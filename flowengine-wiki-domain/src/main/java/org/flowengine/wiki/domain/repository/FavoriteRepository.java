package org.flowengine.wiki.domain.repository;

import org.flowengine.wiki.domain.common.PageResult;
import org.flowengine.wiki.domain.entity.WikiFavorite;

import java.util.List;
import java.util.Set;

/**
 * 收藏仓储端口。
 * 20261127-chenweihua：insertIfAbsent 返回 true 表示「本次真的新增了」，
 * 应用层据此决定是否给 favorite_count 加一，保证计数不漂移。
 */
public interface FavoriteRepository {

    /** 幂等收藏：唯一键冲突视为已收藏，返回 false */
    boolean insertIfAbsent(WikiFavorite favorite);

    /** 取消收藏：返回影响行数（0 表示本就未收藏，调用方不扣计数） */
    int softDelete(Long userId, Long articleId);

    /** 我的收藏分页（收藏时间倒序） */
    PageResult<WikiFavorite> pageByUser(Long userId, int pageNum, int pageSize);

    /** 本页文档中当前用户已收藏的 id 集合（列表组装禁 N+1） */
    Set<Long> selectFavoritedArticleIds(Long userId, List<Long> articleIds);

    /** 文档被删除时级联清理 */
    int softDeleteByArticleId(Long articleId);
}
