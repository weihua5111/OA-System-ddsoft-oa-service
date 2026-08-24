package org.flowengine.wiki.infrastructure.wiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiArticlePO;

/**
 * 词条Mapper接口
 */
@Mapper
public interface WikiArticleMapper extends BaseMapper<WikiArticlePO> {

    /**
     * 分页查询词条
     */
    IPage<WikiArticlePO> selectPageByCondition(Page<WikiArticlePO> page,
                                               @Param("keyword") String keyword,
                                               @Param("categoryId") Long categoryId,
                                               @Param("status") String status);

    /**
     * 根据关键词搜索词条
     */
    IPage<WikiArticlePO> searchByKeyword(Page<WikiArticlePO> page,
                                         @Param("keyword") String keyword);

    /**
     * 查询热门词条
     */
    @Select("SELECT * FROM fe_wiki_article WHERE status = 'published' AND del_flag = '0' " +
            "ORDER BY read_count DESC, like_count DESC LIMIT #{limit}")
    java.util.List<WikiArticlePO> selectHotArticles(@Param("limit") int limit);

    /**
     * 查询最新词条
     */
    @Select("SELECT * FROM fe_wiki_article WHERE status = 'published' AND del_flag = '0' " +
            "ORDER BY create_time DESC LIMIT #{limit}")
    java.util.List<WikiArticlePO> selectLatestArticles(@Param("limit") int limit);

    /**
     * 查询置顶词条
     */
    @Select("SELECT * FROM fe_wiki_article WHERE status = 'published' AND del_flag = '0' AND top_status = '1' " +
            "ORDER BY update_time DESC")
    java.util.List<WikiArticlePO> selectTopArticles();

    /**
     * 查询精华词条
     */
    @Select("SELECT * FROM fe_wiki_article WHERE status = 'published' AND del_flag = '0' AND essence_status = '1' " +
            "ORDER BY update_time DESC LIMIT #{limit}")
    java.util.List<WikiArticlePO> selectEssenceArticles(@Param("limit") int limit);

    /**
     * 根据用户ID查询词条
     */
    IPage<WikiArticlePO> selectPageByUserId(Page<WikiArticlePO> page, @Param("userId") Long userId);

    /**
     * 更新阅读次数
     */
    @Select("UPDATE fe_wiki_article SET read_count = read_count + 1 WHERE id = #{id}")
    void incrementReadCount(@Param("id") Long id);

    /**
     * 更新点赞次数
     */
    @Select("UPDATE fe_wiki_article SET like_count = like_count + 1 WHERE id = #{id}")
    void incrementLikeCount(@Param("id") Long id);

    /**
     * 递减收藏次数
     */
    @Select("UPDATE fe_wiki_article SET favorite_count = favorite_count - 1 WHERE id = #{id} AND favorite_count > 0")
    void decrementFavoriteCount(@Param("id") Long id);

    /**
     * 递增收藏次数
     */
    @Select("UPDATE fe_wiki_article SET favorite_count = favorite_count + 1 WHERE id = #{id}")
    void incrementFavoriteCount(@Param("id") Long id);

    /**
     * 递减收藏次数
     */
    void decrementFavoriteCountById(@Param("id") Long id);

    /**
     * 统计分类下词条数量
     */
    @Select("SELECT COUNT(*) FROM fe_wiki_article WHERE category_id = #{categoryId} AND del_flag = '0'")
    long countByCategoryId(@Param("categoryId") Long categoryId);

    /**
     * 统计用户词条数量
     */
    @Select("SELECT COUNT(*) FROM fe_wiki_article WHERE user_id = #{userId} AND del_flag = '0'")
    long countByUserId(@Param("userId") Long userId);
}
