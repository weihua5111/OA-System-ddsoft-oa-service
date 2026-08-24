package org.flowengine.wiki.infrastructure.wiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiCategoryPO;

import java.util.List;

/**
 * 词条分类Mapper接口
 */
@Mapper
public interface WikiCategoryMapper extends BaseMapper<WikiCategoryPO> {

    /**
     * 根据父级ID查询分类列表
     */
    @Select("SELECT * FROM fe_wiki_category WHERE parent_id = #{parentId} AND del_flag = '0' ORDER BY sort ASC")
    List<WikiCategoryPO> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 根据分类编码查询
     */
    @Select("SELECT * FROM fe_wiki_category WHERE category_code = #{categoryCode} AND del_flag = '0' LIMIT 1")
    WikiCategoryPO selectByCategoryCode(@Param("categoryCode") String categoryCode);

    /**
     * 查询所有启用的分类
     */
    @Select("SELECT * FROM fe_wiki_category WHERE del_flag = '0' AND status = '1' ORDER BY sort ASC")
    List<WikiCategoryPO> selectAllEnabled();

    /**
     * 查询热门分类(按词条数量排序)
     */
    @Select("SELECT * FROM fe_wiki_category WHERE del_flag = '0' AND status = '1' ORDER BY entry_count DESC LIMIT #{limit}")
    List<WikiCategoryPO> selectHotCategories(@Param("limit") int limit);

    /**
     * 更新词条数量
     */
    @Select("UPDATE fe_wiki_category SET entry_count = entry_count + 1 WHERE id = #{id}")
    void incrementEntryCount(@Param("id") Long id);

    /**
     * 递减词条数量
     */
    @Select("UPDATE fe_wiki_category SET entry_count = entry_count - 1 WHERE id = #{id} AND entry_count > 0")
    void decrementEntryCount(@Param("id") Long id);
}
