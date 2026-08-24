package org.flowengine.wiki.infrastructure.wiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiLikePO;

/**
 * 词条点赞Mapper接口
 */
@Mapper
public interface WikiLikeMapper extends BaseMapper<WikiLikePO> {

    /**
     * 根据用户ID和词条ID查询
     */
    @Select("SELECT * FROM fe_wiki_like WHERE user_id = #{userId} AND article_id = #{articleId} LIMIT 1")
    WikiLikePO selectByUserIdAndArticleId(@Param("userId") Long userId,
                                            @Param("articleId") Long articleId);

    /**
     * 检查是否已点赞
     */
    @Select("SELECT COUNT(*) > 0 FROM fe_wiki_like WHERE user_id = #{userId} AND article_id = #{articleId}")
    boolean existsByUserIdAndArticleId(@Param("userId") Long userId,
                                        @Param("articleId") Long articleId);

    /**
     * 删除用户点赞
     */
    @Select("DELETE FROM fe_wiki_like WHERE user_id = #{userId} AND article_id = #{articleId}")
    void deleteByUserIdAndArticleId(@Param("userId") Long userId,
                                     @Param("articleId") Long articleId);

    /**
     * 统计词条被点赞次数
     */
    @Select("SELECT COUNT(*) FROM fe_wiki_like WHERE article_id = #{articleId}")
    long countByArticleId(@Param("articleId") Long articleId);
}
