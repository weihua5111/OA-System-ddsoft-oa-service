package org.flowengine.wiki.infrastructure.wiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiFavoritePO;

/**
 * 词条收藏Mapper接口
 */
@Mapper
public interface WikiFavoriteMapper extends BaseMapper<WikiFavoritePO> {

    /**
     * 根据用户ID查询收藏列表
     */
    IPage<WikiFavoritePO> selectPageByUserId(Page<WikiFavoritePO> page, @Param("userId") Long userId);

    /**
     * 根据用户ID和词条ID查询
     */
    @Select("SELECT * FROM fe_wiki_favorite WHERE user_id = #{userId} AND article_id = #{articleId} LIMIT 1")
    WikiFavoritePO selectByUserIdAndArticleId(@Param("userId") Long userId,
                                               @Param("articleId") Long articleId);

    /**
     * 检查是否已收藏
     */
    @Select("SELECT COUNT(*) > 0 FROM fe_wiki_favorite WHERE user_id = #{userId} AND article_id = #{articleId}")
    boolean existsByUserIdAndArticleId(@Param("userId") Long userId,
                                        @Param("articleId") Long articleId);

    /**
     * 删除用户收藏
     */
    @Select("DELETE FROM fe_wiki_favorite WHERE user_id = #{userId} AND article_id = #{articleId}")
    void deleteByUserIdAndArticleId(@Param("userId") Long userId,
                                     @Param("articleId") Long articleId);

    /**
     * 统计用户收藏数量
     */
    @Select("SELECT COUNT(*) FROM fe_wiki_favorite WHERE user_id = #{userId}")
    long countByUserId(@Param("userId") Long userId);

    /**
     * 统计词条被收藏次数
     */
    @Select("SELECT COUNT(*) FROM fe_wiki_favorite WHERE article_id = #{articleId}")
    long countByArticleId(@Param("articleId") Long articleId);
}
