package org.flowengine.cms.infrastructure.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.cms.infrastructure.cms.persistence.FeCmsCategoryPO;

import java.util.List;
import java.util.Map;

/**
 * CMS栏目Mapper
 */
public interface FeCmsCategoryMapper extends BaseMapper<FeCmsCategoryPO> {

    /**
     * 按站点ID查询栏目列表
     */
    @Select("SELECT * FROM fe_cms_category WHERE site_id = #{siteId} AND del_flag = '0' ORDER BY sort_order ASC, id ASC")
    List<FeCmsCategoryPO> selectBySiteId(@Param("siteId") Long siteId);

    /**
     * 按父级ID查询子栏目列表
     */
    @Select("SELECT * FROM fe_cms_category WHERE parent_id = #{parentId} AND del_flag = '0' ORDER BY sort_order ASC, id ASC")
    List<FeCmsCategoryPO> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 查询栏目统计信息
     */
    @Select("SELECT category_id, COUNT(*) as article_count FROM fe_cms_article WHERE del_flag = '0' GROUP BY category_id")
    List<Map<String, Object>> selectCategoryStats();

    /**
     * 按栏目ID查询文章统计
     */
    @Select("SELECT category_id, COUNT(*) as count FROM fe_cms_article WHERE category_id = #{categoryId} AND del_flag = '0' GROUP BY category_id")
    List<Map<String, Object>> selectCategoryArticleStats(@Param("categoryId") Long categoryId);
}