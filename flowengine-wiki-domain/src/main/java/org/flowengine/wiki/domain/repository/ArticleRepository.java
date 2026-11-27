package org.flowengine.wiki.domain.repository;

import org.flowengine.wiki.domain.common.PageResult;
import org.flowengine.wiki.domain.entity.WikiArticle;

import java.util.List;
import java.util.Map;

/**
 * 文档仓储端口。
 * 20261127-chenweihua：列表查询用「只读条件对象」的方式会引入跨层 DTO，
 * 这里按 answer 域惯例用显式参数；排序口径只有 latest/hot 两种，由实现翻译成 SQL。
 */
public interface ArticleRepository {

    WikiArticle selectById(Long id);

    List<WikiArticle> selectByIds(List<Long> ids);

    /**
     * 文档分页。
     *
     * @param spaceId        空间（null 不限）
     * @param categoryIds    目录 id 集合（null/空 不限；调用方已展开子孙目录，点击一级目录能看到整棵子树）
     * @param authorId       作者（null 不限；「我的文档」传当前用户）
     * @param keyword        关键词（标题或纯文本 ILIKE，null 不限）
     * @param status         状态（null 表示按 onlyPublished 决定）
     * @param onlyPublished  true 时只取 published（前台列表）
     * @param order          latest 按置顶+发布时间 / hot 按置顶+阅读量
     */
    PageResult<WikiArticle> page(Long spaceId, List<Long> categoryIds, Long authorId, String keyword,
                                 String status, boolean onlyPublished, String order,
                                 int pageNum, int pageSize);

    int insert(WikiArticle article);

    /** 只更新 title/summary/content/content_text/tags/category_id/version/update_* */
    int updateContent(WikiArticle article);

    /** 只更新 status/publish_time/version/update_* */
    int updateStatus(WikiArticle article);

    int markTop(Long id, String flag);

    int markEssence(Long id, String flag);

    int softDeleteById(Long id);

    int incrReadCount(Long id);

    int incrLikeCount(Long id, int delta);

    int incrFavoriteCount(Long id, int delta);

    /** 空间下的已发布文档数（按空间聚合，空间列表一次查回，禁 N+1） */
    Map<Long, Long> countPublishedBySpaceIds(List<Long> spaceIds);

    /** 目录下的已发布文档数（按目录聚合，目录树一次查回，禁 N+1） */
    Map<Long, Long> countPublishedByCategoryIds(List<Long> categoryIds);

    /** 目录下文档数（含草稿/归档，删除目录前的空校验） */
    int countByCategoryId(Long categoryId);

    /** 空间下文档数（含草稿/归档，删除空间前的空校验） */
    int countBySpaceId(Long spaceId);
}
