package org.flowengine.wiki.infrastructure.wiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiVersionPO;

import java.util.List;

/**
 * 词条版本Mapper接口
 */
@Mapper
public interface WikiVersionMapper extends BaseMapper<WikiVersionPO> {

    /**
     * 根据词条ID查询版本历史
     */
    @Select("SELECT * FROM fe_wiki_version WHERE article_id = #{articleId} ORDER BY version DESC")
    List<WikiVersionPO> selectByArticleId(@Param("articleId") Long articleId);

    /**
     * 根据词条ID查询最新版本
     */
    @Select("SELECT * FROM fe_wiki_version WHERE article_id = #{articleId} ORDER BY version DESC LIMIT 1")
    WikiVersionPO selectLatestByArticleId(@Param("articleId") Long articleId);

    /**
     * 根据词条ID和版本号查询
     */
    @Select("SELECT * FROM fe_wiki_version WHERE article_id = #{articleId} AND version = #{version} LIMIT 1")
    WikiVersionPO selectByArticleIdAndVersion(@Param("articleId") Long articleId,
                                               @Param("version") Integer version);

    /**
     * 分页查询用户修改的版本列表
     */
    IPage<WikiVersionPO> selectPageByUserId(Page<WikiVersionPO> page, @Param("userId") Long userId);

    /**
     * 统计用户修改词条数量
     */
    @Select("SELECT COUNT(DISTINCT article_id) FROM fe_wiki_version WHERE user_id = #{userId}")
    long countByUserId(@Param("userId") Long userId);
}
