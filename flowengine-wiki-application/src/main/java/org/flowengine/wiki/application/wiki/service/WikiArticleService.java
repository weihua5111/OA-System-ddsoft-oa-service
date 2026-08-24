package org.flowengine.wiki.application.wiki.service;

import org.flowengine.wiki.application.wiki.dto.WikiArticleCreateDTO;
import org.flowengine.wiki.application.wiki.dto.WikiArticleQueryDTO;
import org.flowengine.wiki.application.wiki.dto.WikiArticleUpdateDTO;

import java.util.List;
import java.util.Map;

/**
 * 词条应用服务接口
 */
public interface WikiArticleService {

    /**
     * 创建词条
     */
    Long createArticle(WikiArticleCreateDTO dto, String userId);

    /**
     * 更新词条
     */
    boolean updateArticle(WikiArticleUpdateDTO dto, String userId);

    /**
     * 删除词条
     */
    boolean deleteArticle(Long id, String userId);

    /**
     * 获取词条详情
     */
    Map<String, Object> getArticleDetail(Long id, Long userId);

    /**
     * 分页查询词条列表
     */
    Map<String, Object> findArticlePage(WikiArticleQueryDTO query);

    /**
     * 搜索词条
     */
    List<Map<String, Object>> searchArticles(String keyword, int pageNo, int pageSize);

    /**
     * 获取热门词条
     */
    List<Map<String, Object>> getHotArticles(int limit);

    /**
     * 获取最新词条
     */
    List<Map<String, Object>> getLatestArticles(int limit);

    /**
     * 获取置顶词条
     */
    List<Map<String, Object>> getTopArticles();

    /**
     * 获取精华词条
     */
    List<Map<String, Object>> getEssenceArticles(int limit);

    /**
     * 词条点赞
     */
    boolean likeArticle(Long articleId, Long userId);

    /**
     * 取消点赞
     */
    boolean unlikeArticle(Long articleId, Long userId);

    /**
     * 收藏词条
     */
    boolean favoriteArticle(Long articleId, Long userId);

    /**
     * 取消收藏
     */
    boolean unfavoriteArticle(Long articleId, Long userId);

    /**
     * 异步增加阅读量
     */
    void increaseViewCountAsync(Long articleId);

    /**
     * 获取用户收藏列表
     */
    Map<String, Object> getUserFavorites(Long userId, int pageNo, int pageSize);

    /**
     * 获取用户词条列表
     */
    Map<String, Object> getUserArticles(Long userId, int pageNo, int pageSize);

    /**
     * 获取版本历史
     */
    List<Map<String, Object>> getVersionHistory(Long articleId);

    /**
     * 获取版本详情
     */
    Map<String, Object> getVersionDetail(Long articleId, Integer version);
}
