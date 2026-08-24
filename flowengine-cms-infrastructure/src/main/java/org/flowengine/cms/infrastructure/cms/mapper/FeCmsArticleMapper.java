package org.flowengine.cms.infrastructure.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.cms.infrastructure.cms.persistence.FeCmsArticlePO;

import java.util.List;
import java.util.Map;

/**
 * CMS文章Mapper
 */
public interface FeCmsArticleMapper extends BaseMapper<FeCmsArticlePO> {

    /**
     * 查询文章统计信息
     */
    @Select("SELECT category_id, COUNT(*) as article_count, " +
            "SUM(CASE WHEN view_count IS NOT NULL THEN view_count ELSE 0 END) as view_count, " +
            "SUM(CASE WHEN comment_count IS NOT NULL THEN comment_count ELSE 0 END) as comment_count " +
            "FROM fe_cms_article WHERE site_id = #{siteId} AND del_flag = '0' GROUP BY category_id")
    List<Map<String, Object>> selectArticleStats(@Param("siteId") Long siteId);

    /**
     * 查询文章排行
     */
    @Select("SELECT a.id, a.article_title, a.view_count, a.like_count, a.comment_count " +
            "FROM fe_cms_article a " +
            "WHERE a.del_flag = '0' " +
            "AND (#{siteId} IS NULL OR a.site_id = #{siteId}) " +
            "ORDER BY a.#{orderBy} DESC LIMIT #{limit}")
    List<Map<String, Object>> selectArticleRanking(@Param("siteId") Long siteId,
                                                   @Param("orderBy") String orderBy,
                                                   @Param("limit") int limit);
}